# Eco-Dump Radar

Eco-Dump Radar is a CivicTech platform for reporting illegal dumping, validating evidence, coordinating cleanup, and making municipal response more transparent.

## Product vision and guardrails

- Citizens submit reports and photos through the application. Location evidence comes only from camera EXIF metadata or browser/app geolocation.
- Social-media ingestion is simulated: the platform recognizes the `[REPORTE-BASURA]` marker in test or explicitly simulated content. It is not an integration that monitors or scrapes social networks.
- The platform does not use physical IoT hardware, external GPS sensors, blockchain, or cryptocurrency.
- A private Telegram bot is reserved exclusively for Super Admin operations. It is not a citizen reporting channel.

## Architecture

The platform uses a Hub-and-Spoke, multi-account AWS topology. Public application traffic enters the Hub through Nginx, reaches the Hub API Gateway, and is routed to services registered with Eureka in Spoke 1. The API Gateway uses the Spoke 1 Application Load Balancer for service traffic. The Config Server provides shared runtime configuration.

```text
Web application
  -> Nginx reverse proxy (Hub)
  -> AWS ALB (Hub edge)
  -> Spring Cloud Gateway
  -> Eureka-discovered services (Spoke 1)
```

| Component | Responsibility |
| --- | --- |
| `discovery-server` | Eureka service discovery |
| `config-server` | Central Spring configuration |
| `api-gateway` | Public API routing to backend services |
| `auth-user-service` | Account registration, authentication, and JWT issuance |
| `report-command-service` | Report creation and command-side persistence |
| `media-storage-service` | JWT-protected media metadata and S3 pre-signed upload/download URLs |
| Kafka | Domain events and CQRS/read-model synchronization |
| RabbitMQ | Point-to-point work, notifications, and n8n webhook triggers |
| PostgreSQL / RDS | Relational service data, isolated by service |
| S3 and DynamoDB | Media objects and media metadata/validation state |
| OpenTelemetry, Grafana LGTM, Sentry | Traces, metrics, logs, and error monitoring |

Services emit OpenTelemetry data for the Grafana LGTM stack and use Sentry for error tracking. Trace identifiers are included in application log patterns and propagated through HTTP headers.

### Implemented service scope through EDR-28

The repository currently includes the gateway, Eureka discovery, centralized configuration, authentication, report-command handling, and media storage. The media API issues pre-signed S3 PUT/GET URLs, records PENDING metadata in DynamoDB, validates JWTs, and exposes metadata/validation state. S3 ObjectCreated events invoke a Lambda handler that calculates SHA-256, checks optional declared GPS against EXIF GPS, and marks the record READY or REJECTED. Rejected objects are tagged for lifecycle cleanup.

### Roadmap

Planned capabilities include report query/read-model services, automated report classification, municipal field-operator assignment and cleanup workflow, notification delivery, and production social-platform integrations only where explicitly approved and privacy-compliant. These roadmap items are not represented as implemented services in this repository.

## Local development

### Prerequisites

- JDK 21
- Docker and Docker Compose
- Terraform 1.5 or later for infrastructure work
- AWS credentials only when calling real AWS resources; the local media service expects AWS SDK default credentials

### Gradle

```powershell
.\gradlew.bat projects
.\gradlew.bat test
.\gradlew.bat :services:media-storage-service:test
.\gradlew.bat :services:media-storage-service:bootJar
```

### Docker Compose

Run the local integration stack from the repository root:

```powershell
docker compose -f docker-compose.ci.yml up --build
docker compose -f docker-compose.ci.yml down
```

The CI Compose service uses local placeholder AWS credentials so the application can start without an AWS account. It does not provide a local S3/DynamoDB emulator; media API operations require AWS connectivity and a configured bucket/table.

### Terraform

Format both environments and initialize/validate each workspace before planning:

```powershell
terraform -chdir=infra/terraform/environments/qa fmt -recursive
terraform -chdir=infra/terraform/environments/prod fmt -recursive
terraform -chdir=infra/terraform/environments/qa init
terraform -chdir=infra/terraform/environments/qa validate
terraform -chdir=infra/terraform/environments/prod init
terraform -chdir=infra/terraform/environments/prod validate
```

QA and production use separate Hub and Spoke 1 AWS CLI profiles declared in each environment's `providers.tf`. Configure the matching profiles before running `terraform plan` or `terraform apply`. Review plans carefully: S3 media buckets retain user uploads, while rejected uploads are tagged for a seven-day lifecycle cleanup.

## Media API

All endpoints require a valid `Authorization: Bearer <JWT>` header.

| Method | Path | Purpose |
| --- | --- | --- |
| `POST` | `/api/v1/media/presign-upload` | Create a PENDING metadata record and return a short-lived pre-signed S3 PUT URL |
| `GET` | `/api/v1/media/{mediaId}/presign-download` | Return media metadata and a short-lived pre-signed S3 GET URL |
| `GET` | `/api/v1/media/{mediaId}` | Return media metadata and processing/validation status |

Upload JSON accepts `fileName` and `contentType` (both required), and optional `expectedSha256`, `gpsLatitude`, and `gpsLongitude`. SHA-256 values must contain 64 hexadecimal characters; GPS latitude and longitude must be supplied together. The uploader and `SUPER_ADMIN` are the only principals authorized to read metadata or request a download URL.

The pre-signed PUT request must use the same `Content-Type` used to request the URL. Upload URLs expire after 15 minutes by default.

## Configuration

Key media service environment variables:

| Variable | Default / purpose |
| --- | --- |
| `AWS_REGION` | `us-east-1` |
| `MEDIA_BUCKET` | S3 bucket for image objects |
| `MEDIA_METADATA_TABLE` | DynamoDB table for media metadata |
| `MEDIA_PRESIGN_DURATION` | Pre-signed URL TTL (default `15m`) |
| `JWT_SECRET` | Shared signing secret; must match the authentication service |
| `CONFIG_SERVER_URI` | Config Server base URL (optional import) |
| `EUREKA_URI` | Eureka registration URL |
| `OTEL_EXPORTER_OTLP_ENDPOINT` | OpenTelemetry collector endpoint |
| `SENTRY_DSN` | Optional Sentry project DSN |

In AWS, the service obtains credentials from the Spoke 1 EC2 instance profile. Do not put AWS access keys in application configuration or commit secrets.

## GitFlow

Feature and bug-fix work follows this promotion path:

```text
feature/* or fix/* -> dev -> qa -> release/vX.Y.Z -> prod
```

Open pull requests at each promotion boundary and validate the destination environment before moving forward. For a `release/*` to `prod` pull request, select **Create a merge commit**. Do not use **Squash and merge** for that promotion because the release history must remain connected to the production branch.
