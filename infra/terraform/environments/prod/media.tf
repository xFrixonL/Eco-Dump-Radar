data "archive_file" "media_processor" {
  type        = "zip"
  source_file = "${path.module}/../../../lambda/media-processor/handler.py"
  output_path = "${path.module}/.terraform/media-processor.zip"
}

resource "aws_s3_bucket" "media" {
  provider      = aws.spoke1
  bucket        = "edr-${var.environment}-${data.aws_caller_identity.spoke1.account_id}-media"
  force_destroy = false

  tags = {
    Name        = "edr-${var.environment}-media"
    Environment = var.environment
  }
}

resource "aws_s3_bucket_public_access_block" "media" {
  provider                = aws.spoke1
  bucket                  = aws_s3_bucket.media.id
  block_public_acls       = true
  block_public_policy     = true
  ignore_public_acls      = true
  restrict_public_buckets = true
}

resource "aws_s3_bucket_server_side_encryption_configuration" "media" {
  provider = aws.spoke1
  bucket   = aws_s3_bucket.media.id

  rule {
    apply_server_side_encryption_by_default {
      sse_algorithm = "AES256"
    }
  }
}

resource "aws_s3_bucket_cors_configuration" "media" {
  provider = aws.spoke1
  bucket   = aws_s3_bucket.media.id

  cors_rule {
    allowed_headers = ["*"]
    allowed_methods = ["PUT", "GET", "HEAD"]
    allowed_origins = ["*"]
    expose_headers  = ["ETag"]
    max_age_seconds = 3000
  }
}

resource "aws_s3_bucket_lifecycle_configuration" "media" {
  provider = aws.spoke1
  bucket   = aws_s3_bucket.media.id

  rule {
    id     = "expire-rejected-media"
    status = "Enabled"

    filter {
      tag {
        key   = "cleanup"
        value = "true"
      }
    }

    expiration {
      days = 7
    }
  }

  rule {
    id     = "abort-incomplete-media-uploads"
    status = "Enabled"

    filter {
      prefix = "media/"
    }

    abort_incomplete_multipart_upload {
      days_after_initiation = 7
    }
  }
}

resource "aws_dynamodb_table" "media_metadata" {
  provider     = aws.spoke1
  name         = "edr-${var.environment}-media-metadata"
  billing_mode = "PAY_PER_REQUEST"
  hash_key     = "mediaId"

  attribute {
    name = "mediaId"
    type = "S"
  }

  ttl {
    attribute_name = "cleanupAfter"
    enabled        = true
  }

  tags = {
    Name        = "edr-${var.environment}-media-metadata"
    Environment = var.environment
  }
}

resource "aws_iam_role" "spoke1_media_access" {
  provider = aws.spoke1
  name     = "edr-${var.environment}-spoke1-media-access"

  assume_role_policy = jsonencode({
    Version = "2012-10-17"
    Statement = [{
      Effect = "Allow"
      Principal = {
        Service = "ec2.amazonaws.com"
      }
      Action = "sts:AssumeRole"
    }]
  })
}

resource "aws_iam_role_policy" "spoke1_media_access" {
  provider = aws.spoke1
  name     = "edr-${var.environment}-media-storage-access"
  role     = aws_iam_role.spoke1_media_access.id

  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [
      {
        Effect = "Allow"
        Action = [
          "dynamodb:GetItem",
          "dynamodb:PutItem",
          "dynamodb:UpdateItem"
        ]
        Resource = aws_dynamodb_table.media_metadata.arn
      },
      {
        Effect = "Allow"
        Action = [
          "s3:GetObject",
          "s3:PutObject",
          "s3:PutObjectTagging"
        ]
        Resource = "${aws_s3_bucket.media.arn}/*"
      }
    ]
  })
}

resource "aws_iam_instance_profile" "spoke1_media_access" {
  provider = aws.spoke1
  name     = "edr-${var.environment}-spoke1-media-access"
  role     = aws_iam_role.spoke1_media_access.name
}

resource "aws_iam_role" "media_processor" {
  provider = aws.spoke1
  name     = "edr-${var.environment}-media-processor"

  assume_role_policy = jsonencode({
    Version = "2012-10-17"
    Statement = [{
      Effect = "Allow"
      Principal = {
        Service = "lambda.amazonaws.com"
      }
      Action = "sts:AssumeRole"
    }]
  })
}

resource "aws_iam_role_policy" "media_processor" {
  provider = aws.spoke1
  name     = "edr-${var.environment}-media-processor-access"
  role     = aws_iam_role.media_processor.id

  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [
      {
        Effect   = "Allow"
        Action   = ["s3:GetObject", "s3:PutObjectTagging"]
        Resource = "${aws_s3_bucket.media.arn}/*"
      },
      {
        Effect   = "Allow"
        Action   = ["dynamodb:GetItem", "dynamodb:UpdateItem"]
        Resource = aws_dynamodb_table.media_metadata.arn
      }
    ]
  })
}

resource "aws_iam_role_policy_attachment" "media_processor_logs" {
  provider   = aws.spoke1
  role       = aws_iam_role.media_processor.name
  policy_arn = "arn:aws:iam::aws:policy/service-role/AWSLambdaBasicExecutionRole"
}

resource "aws_lambda_function" "media_processor" {
  provider         = aws.spoke1
  function_name    = "edr-${var.environment}-media-processor"
  role             = aws_iam_role.media_processor.arn
  handler          = "handler.handler"
  runtime          = "python3.12"
  filename         = data.archive_file.media_processor.output_path
  source_code_hash = data.archive_file.media_processor.output_base64sha256
  timeout          = 30
  memory_size      = 256

  environment {
    variables = {
      MEDIA_METADATA_TABLE = aws_dynamodb_table.media_metadata.name
    }
  }

  depends_on = [
    aws_iam_role_policy.media_processor,
    aws_iam_role_policy_attachment.media_processor_logs
  ]

  tags = {
    Name        = "edr-${var.environment}-media-processor"
    Environment = var.environment
  }
}

resource "aws_lambda_permission" "allow_media_bucket" {
  provider       = aws.spoke1
  statement_id   = "AllowMediaBucketObjectCreated"
  action         = "lambda:InvokeFunction"
  function_name  = aws_lambda_function.media_processor.function_name
  principal      = "s3.amazonaws.com"
  source_arn     = aws_s3_bucket.media.arn
  source_account = data.aws_caller_identity.spoke1.account_id
}

resource "aws_s3_bucket_notification" "media_created" {
  provider = aws.spoke1
  bucket   = aws_s3_bucket.media.id

  lambda_function {
    lambda_function_arn = aws_lambda_function.media_processor.arn
    events              = ["s3:ObjectCreated:*"]
    filter_prefix       = "media/"
  }

  depends_on = [aws_lambda_permission.allow_media_bucket]
}
