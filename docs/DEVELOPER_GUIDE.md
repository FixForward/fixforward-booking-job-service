# FixForward Booking and Job Service Developer Guide

## Prerequisites

- JDK 21
- Docker Desktop with Docker Compose
- Maven Wrapper included in this repository

## Build and test

Run unit and application tests with:

```powershell
.\mvnw.cmd test
```

Run the complete verification, including RabbitMQ integration tests, with:

```powershell
.\mvnw.cmd clean verify
```

The integration tests default to RabbitMQ at `localhost:5672` with the default `guest` credentials; set `RABBITMQ_TEST_PORT` to use another local port. GitHub Actions uses the self-hosted Windows runner, starts an isolated RabbitMQ container on an available port, and passes that port to the tests.

## Run with Docker Compose

```powershell
docker compose up --build --detach
docker compose ps
Invoke-RestMethod http://localhost:8086/actuator/health
```

The API listens on port 8086 and PostgreSQL is exposed on port 55436. Flyway applies the versioned schema migrations at application startup. Start RabbitMQ 4 from the shared infrastructure first for event consumption and publishing; this Compose file does not create a broker.

## Booking creation and API

`POST /api/v1/bookings` is intentionally disabled and returns HTTP 410. Booking creation is driven by a validated `QuotationAccepted.v1` event. The consumer obtains an Identity Service client-credentials token, retrieves the authoritative accepted-quotation snapshot, then creates the booking and repair job transactionally.

Read [README.md](../README.md) for the supported scheduling, technician assignment, repair-job status, history, and inspection endpoints. Read the [K5.12 integration contract](./K5.12-quotation-integration.md) for event, authentication, idempotency, and runtime configuration details.

## Cross-service E2E

The Windows self-hosted workflow verifies a Booking repair-job transition through the transactional outbox, RabbitMQ, and Notification Service. It requires the `CROSS_REPO_READ_TOKEN` repository secret with Contents: Read access to `FixForward/fixforward-notification-service`. The workflow seeds an isolated database fixture because the public booking-creation API is disabled.

## Troubleshooting

- Check services with `docker compose ps` and logs with `docker compose logs booking-service` or `docker compose logs booking-postgres`.
- A 400 response indicates invalid request data; a 404 indicates the requested booking or repair job was not found.
- If Flyway reports a checksum mismatch, do not edit an applied migration; add a new numbered migration instead.
