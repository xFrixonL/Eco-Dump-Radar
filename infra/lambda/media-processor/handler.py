import hashlib
import json
import logging
import os
import struct
import time
from datetime import datetime, timezone
from urllib.parse import unquote_plus

import boto3

LOGGER = logging.getLogger()
LOGGER.setLevel(logging.INFO)

s3 = boto3.client("s3")
dynamodb = boto3.resource("dynamodb")
table = dynamodb.Table(os.environ["MEDIA_METADATA_TABLE"])


def _read_uint(data, offset, size, byte_order):
    if offset < 0 or offset + size > len(data):
        raise ValueError("EXIF offset is outside the image data")
    return int.from_bytes(data[offset:offset + size], byte_order)


def _read_ifd(data, offset, byte_order):
    count = _read_uint(data, offset, 2, byte_order)
    entries = {}
    for index in range(count):
        entry_offset = offset + 2 + index * 12
        tag = _read_uint(data, entry_offset, 2, byte_order)
        value_type = _read_uint(data, entry_offset + 2, 2, byte_order)
        value_count = _read_uint(data, entry_offset + 4, 4, byte_order)
        value_offset = entry_offset + 8
        entries[tag] = (value_type, value_count, value_offset)
    return entries


def _entry_value_offset(data, entry, byte_order):
    value_type, value_count, value_offset = entry
    value_size = {1: 1, 2: 1, 3: 2, 4: 4, 5: 8}.get(value_type)
    if value_size is None:
        raise ValueError("Unsupported EXIF value type")
    total_size = value_size * value_count
    if total_size <= 4:
        return value_offset
    return _read_uint(data, value_offset, 4, byte_order)


def _read_ascii(data, entry, byte_order):
    _, value_count, value_offset = entry
    offset = _entry_value_offset(data, entry, byte_order)
    return data[offset:offset + value_count].rstrip(b"\x00").decode("ascii")


def _read_rationals(data, entry, byte_order):
    value_type, value_count, _ = entry
    if value_type != 5:
        raise ValueError("GPS coordinate is not stored as a rational")
    offset = _entry_value_offset(data, entry, byte_order)
    values = []
    for index in range(value_count):
        numerator = _read_uint(data, offset + index * 8, 4, byte_order)
        denominator = _read_uint(data, offset + index * 8 + 4, 4, byte_order)
        if denominator == 0:
            raise ValueError("GPS coordinate has a zero denominator")
        values.append(numerator / denominator)
    return values


def _coordinate(data, entries, value_tag, reference_tag, byte_order):
    degrees, minutes, seconds = _read_rationals(data, entries[value_tag], byte_order)
    reference = _read_ascii(data, entries[reference_tag], byte_order).upper()
    if minutes >= 60 or seconds >= 60:
        raise ValueError("GPS minutes or seconds are out of range")
    value = degrees + minutes / 60 + seconds / 3600
    if reference in ("S", "W"):
        value = -value
    elif reference not in ("N", "E"):
        raise ValueError("GPS reference is invalid")
    return value


def _gps_from_tiff(tiff_data):
    byte_order_marker = tiff_data[:2]
    if byte_order_marker == b"II":
        byte_order = "little"
    elif byte_order_marker == b"MM":
        byte_order = "big"
    else:
        return None

    if _read_uint(tiff_data, 2, 2, byte_order) != 42:
        return None
    ifd_offset = _read_uint(tiff_data, 4, 4, byte_order)
    ifd0 = _read_ifd(tiff_data, ifd_offset, byte_order)
    gps_entry = ifd0.get(0x8825)
    if gps_entry is None:
        return None

    gps_offset = _read_uint(tiff_data, gps_entry[2], 4, byte_order)
    gps_entries = _read_ifd(tiff_data, gps_offset, byte_order)
    required_tags = (1, 2, 3, 4)
    if any(tag not in gps_entries for tag in required_tags):
        return None

    latitude = _coordinate(tiff_data, gps_entries, 2, 1, byte_order)
    longitude = _coordinate(tiff_data, gps_entries, 4, 3, byte_order)
    if abs(latitude) > 90 or abs(longitude) > 180:
        raise ValueError("GPS coordinate is out of range")
    return latitude, longitude


def extract_gps_coordinates(image_bytes):
    if len(image_bytes) < 4 or image_bytes[:2] != b"\xff\xd8":
        return None

    offset = 2
    while offset + 4 <= len(image_bytes):
        if image_bytes[offset] != 0xFF:
            return None
        while offset < len(image_bytes) and image_bytes[offset] == 0xFF:
            offset += 1
        if offset >= len(image_bytes):
            return None
        marker = image_bytes[offset]
        offset += 1
        if marker in (0xD9, 0xDA):
            return None
        segment_length = int.from_bytes(image_bytes[offset:offset + 2], "big")
        if segment_length < 2 or offset + segment_length > len(image_bytes):
            return None
        segment = image_bytes[offset + 2:offset + segment_length]
        if marker == 0xE1 and segment.startswith(b"Exif\x00\x00"):
            try:
                return _gps_from_tiff(segment[6:])
            except (IndexError, KeyError, UnicodeDecodeError, ValueError, struct.error):
                return None
        offset += segment_length
    return None


def _validate_coordinates(expected, actual):
    if expected is None:
        return True
    if actual is None:
        return False
    return abs(expected[0] - actual[0]) <= 0.01 and abs(expected[1] - actual[1]) <= 0.01


def _prepare_thumbnail(media_id, object_key):
    LOGGER.info("Thumbnail generation hook ready for media %s at %s", media_id, object_key)


def _schedule_cleanup(bucket, object_key, validation_status):
    if validation_status != "VALID":
        s3.put_object_tagging(
            Bucket=bucket,
            Key=object_key,
            Tagging={"TagSet": [{"Key": "cleanup", "Value": "true"}]},
        )


def handler(event, context):
    results = []
    for record in event.get("Records", []):
        bucket = record["s3"]["bucket"]["name"]
        object_key = unquote_plus(record["s3"]["object"]["key"])
        key_parts = object_key.split("/")
        if len(key_parts) < 3 or key_parts[0] != "media":
            LOGGER.warning("Ignoring object outside the expected media key prefix: %s", object_key)
            continue
        media_id = key_parts[1]

        response = s3.get_object(Bucket=bucket, Key=object_key)
        image_bytes = response["Body"].read()
        sha256 = hashlib.sha256(image_bytes).hexdigest()
        metadata_response = table.get_item(Key={"mediaId": media_id}, ConsistentRead=True)
        item = metadata_response.get("Item")
        if item is None:
            raise ValueError("No metadata record exists for media id " + media_id)

        expected_coordinates = None
        if "gpsLatitude" in item and "gpsLongitude" in item:
            expected_coordinates = (float(item["gpsLatitude"]), float(item["gpsLongitude"]))
        actual_coordinates = extract_gps_coordinates(image_bytes)
        expected_hash = item.get("expectedSha256")
        hash_matches = expected_hash is None or expected_hash.lower() == sha256
        gps_matches = _validate_coordinates(expected_coordinates, actual_coordinates)

        if not hash_matches:
            validation_status = "INVALID_SHA256"
            validation_message = "Uploaded image SHA-256 does not match the declared hash."
        elif not gps_matches:
            validation_status = "INVALID_GPS"
            validation_message = "EXIF GPS coordinates are missing or do not match the declared coordinates."
        else:
            validation_status = "VALID"
            validation_message = "SHA-256 and supplied GPS coordinates validated."

        status = "READY" if validation_status == "VALID" else "REJECTED"
        update_values = {
            ":sha256": sha256,
            ":status": status,
            ":validationStatus": validation_status,
            ":validationMessage": validation_message,
            ":validatedAt": datetime.now(timezone.utc).isoformat(),
        }
        update_expression = (
            "SET sha256 = :sha256, #status = :status, "
            "validationStatus = :validationStatus, validationMessage = :validationMessage, "
            "validatedAt = :validatedAt"
        )
        expression_names = {"#status": "status"}
        if actual_coordinates is not None:
            update_values[":actualLatitude"] = str(actual_coordinates[0])
            update_values[":actualLongitude"] = str(actual_coordinates[1])
            update_expression += ", exifGpsLatitude = :actualLatitude, exifGpsLongitude = :actualLongitude"
        if status == "REJECTED":
            update_values[":cleanupAfter"] = int(time.time()) + 7 * 24 * 60 * 60
            update_expression += ", cleanupAfter = :cleanupAfter"

        table.update_item(
            Key={"mediaId": media_id},
            UpdateExpression=update_expression,
            ExpressionAttributeNames=expression_names,
            ExpressionAttributeValues=update_values,
        )
        _schedule_cleanup(bucket, object_key, validation_status)
        if validation_status == "VALID":
            _prepare_thumbnail(media_id, object_key)

        results.append({
            "mediaId": media_id,
            "sha256": sha256,
            "validationStatus": validation_status,
            "status": status,
        })
    return {"statusCode": 200, "body": json.dumps(results)}
