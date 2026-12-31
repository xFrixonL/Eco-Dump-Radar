# Eco-Dump Radar — GitHub Copilot Engineering Instructions

## 1. Strict Language & Naming Rules
- **English-Only Engineering:** ALL code, class names, methods, variables, endpoints, configuration keys, comments, commit messages, and technical documentation MUST be written strictly in English.
- **GitFlow & Jira:** Current Jira project key is `EDR`. Follow Conventional Commits with Jira key: `<type>(<scope>): EDR-<id> <description>`.

## 2. Technology Stack & Architecture
- **Backend:** Java 21 (Virtual Threads enabled), Spring Boot 3.x, Spring Cloud, Gradle Multi-Project Monorepo (`services/*` and `libs/*`).
- **Service Discovery & Edge:** Netflix Eureka (`discovery-server`), Spring Cloud Gateway (`api-gateway`), Spring Cloud Config Server (`:8888`), Nginx Reverse Proxy, and AWS Application Load Balancer (ALB).
- **Dual Messaging Brokers:**
  - **Apache Kafka:** Domain events and CQRS read-model synchronization (`ReportCreatedEvent`, `ReportClassifiedEvent`, `ReportCleanedEvent`).
  - **RabbitMQ:** Point-to-point work queues, notifications, and `n8n` webhook triggers.
- **Persistence (Database-per-Service):** Amazon RDS (PostgreSQL), DynamoDB, MongoDB, and Redis (ElastiCache).
- **Forbidden Technologies:** NEVER suggest or generate physical IoT hardware integrations (Arduino, external GPS sensors) or Blockchain/Solidity code. Location capture relies exclusively on device camera EXIF metadata or browser/app geolocation.

## 3. Mandatory Resilience Patterns (Resilience4j + Brokers)
All resilience configurations must use `libs:resilience-starter` and obey these strict rules:
- **Synchronous calls (REST, gRPC, AWS S3, external APIs):** MUST apply `@CircuitBreaker` + `@TimeLimiter` (max 3s–5s) + `@Retry` (Exponential Backoff + Jitter).
- **Asynchronous consumers (Kafka & RabbitMQ):** **NEVER apply Timeout** (`@TimeLimiter` is strictly forbidden on consumers). MUST apply `@Retry` (minimum 3 progressive attempts) and route exhausted messages to Dead Letter Queues (`*.dlq` in RabbitMQ) or Dead Letter Topics (`*.dlt` in Kafka).
- **Transactional Outbox:** Required for atomic DB writes + event publishing.

## 4. RBAC Roles & Observability
- **4 System Roles:** `CITIZEN`, `MUNICIPAL_ADMIN`, `FIELD_OPERATOR`, `SUPER_ADMIN`.
- **Observability:** Maintain compatibility with OpenTelemetry (`trace_id` propagation in logs and headers) and Sentry error tracking.