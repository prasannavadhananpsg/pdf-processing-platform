# PDF Processing Platform (Capstone)

iLovePDF-style system built with **Spring Boot 3**, **PostgreSQL**, **JWT auth**, and **async job processing** (`@Async` background worker).

## Architecture

| Layer | Package | Responsibility |
|-------|---------|----------------|
| **User Service** | `com.pdfplatform.user` | Signup, login, JWT issuance |
| **File Service** | `com.pdfplatform.file` | Upload, metadata, secure download (owner-only) |
| **Job Service** | `com.pdfplatform.job` | Create jobs, idempotency, status API, result download |
| **Processing Worker** | `com.pdfplatform.worker` | Async PDF merge/split/compress/image→PDF |
| **Notifications** | `com.pdfplatform.notification` | Log-based alerts on complete/fail |

```
REST API ──► Job Service ──► @Async Worker ──► PDFBox
                │                    │
                ▼                    ▼
           PostgreSQL          File Storage (per-user paths)
                │
           Caffeine cache (job status TTL)
```

## Key concepts

- **Idempotency**: Send `Idempotency-Key` header on `POST /api/jobs`. Duplicate keys return the same job (DB unique index on `user_id + idempotency_key`).
- **Async processing**: API returns `202 Accepted` immediately; worker runs on `jobExecutor` thread pool.
- **Failure handling**: Up to `app.job.max-retries` retries, then status `FAILED`.
- **Caching**: Job status cached in Caffeine with TTL (`app.cache.job-status-ttl-seconds`, default 300s).
- **Secure files**: Downloads require JWT; files resolved only if `file.user_id == current user`; path traversal blocked in storage layer.

## Prerequisites

- Java 17+
- Maven 3.9+ (or use IDE run)
- Docker (optional, for PostgreSQL)

## Quick start (H2 in-memory)

```bash
cd pdf-processing-platform
mvn spring-boot:run
```

API base: `http://localhost:8080`

## PostgreSQL

```bash
docker compose up -d
set SPRING_PROFILES_ACTIVE=postgres
mvn spring-boot:run
```

## API examples

### 1. Signup & login

```http
POST /api/auth/signup
Content-Type: application/json

{"email":"user@example.com","password":"password123"}
```

```http
POST /api/auth/login
```

Use returned `token` as `Authorization: Bearer <token>`.

### 2. Upload files

```http
POST /api/files/upload
Authorization: Bearer <token>
Content-Type: multipart/form-data

files: file1.pdf
files: file2.pdf
```

### 3. Create merge job (async)

```http
POST /api/jobs
Authorization: Bearer <token>
Idempotency-Key: merge-job-001
Content-Type: application/json

{
  "type": "MERGE",
  "inputFileIds": ["<uuid1>", "<uuid2>"]
}
```

Returns immediately with `"status": "PENDING"`.

### 4. Poll status

```http
GET /api/jobs/{jobId}
```

Statuses: `PENDING` → `PROCESSING` → `COMPLETED` | `FAILED`

### 5. Download result

```http
GET /api/jobs/{jobId}/download
```

### Job types

| Type | Input | Parameters |
|------|-------|------------|
| `MERGE` | 2+ PDFs | — |
| `SPLIT` | 1 PDF | `{"pageRange":"1-3"}` |
| `COMPRESS` | 1 PDF | — |
| `IMAGE_TO_PDF` | 1+ images | — |

## Kafka (optional extension)

This project uses `@Async` for the capstone requirement without extra infrastructure. To switch to Kafka:

1. Add `spring-kafka` dependency.
2. Publish `JobCreatedEvent` from `JobService` instead of calling `jobProcessingWorker.processAsync`.
3. Consume in a `@KafkaListener` that invokes the same `PdfOperationExecutor`.

## Project structure

```
src/main/java/com/pdfplatform/
├── user/          # User Service
├── file/          # File Service
├── job/           # Job Service + cache
├── worker/        # Async Processing Worker
├── notification/  # Log notifications
├── security/      # JWT filter & utils
└── config/        # Security, async, cache
```
