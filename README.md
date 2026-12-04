# FixForward Booking and Job Service

The Booking and Job Service manages bookings and the repair job lifecycle within FixForward.

Its responsibilities include:
- Bookings and appointment scheduling.
- Technician assignments.
- Repair jobs and inspection records.
- Job status history.
- Repair completion workflow.

This repository is a Spring Boot application built with Java 21 and Maven.

## Prerequisites

- JDK 21
- Maven Wrapper (included)
- PostgreSQL 16 for local service execution
- Docker Desktop (if PostgreSQL is started through the shared infrastructure repository)

## PostgreSQL configuration

The service uses its own PostgreSQL database, `booking_job_db`. It does not share another microservice's database.

The connection is configured through environment variables:

| Variable | Default / purpose |
|---|---|
| `DB_URL` | Defaults to `jdbc:postgresql://localhost:5432/booking_job_db` |
| `DB_USERNAME` | Defaults to `fixforward` |
| `DB_PASSWORD` | Required unless `POSTGRES_PASSWORD` is provided |
| `POSTGRES_PASSWORD` | Optional fallback for the shared local PostgreSQL development credential |

Set credentials in your local environment or an untracked environment file. Never commit real passwords or secrets.

Example PowerShell setup:

```powershell
$env:DB_URL = "jdbc:postgresql://localhost:5432/booking_job_db"
$env:DB_USERNAME = "fixforward"
$env:DB_PASSWORD = "<your-local-postgres-password>"
```

The database itself must exist before the application starts. Database provisioning is managed outside the service; the service account should have access only to this service's database.

## Flyway migrations

Flyway is enabled and loads versioned SQL migrations from:

`src/main/resources/db/migration`

Migrations run automatically when the application starts. Do not use Hibernate schema auto-generation to modify the database. Add future schema changes as new versioned migration files; never edit a migration that has already been applied in a shared environment.

The initial R6.2 migration establishes the Flyway migration baseline only. Booking and RepairJob tables are intentionally deferred to their dedicated entity-design tasks.

## Run locally

Start PostgreSQL first, then run:

```powershell
.\mvnw.cmd spring-boot:run
```

The application starts on the Spring Boot default HTTP port, 8080.

## Run tests

```powershell
.\mvnw.cmd test
```

The application-context test uses an isolated in-memory H2 database and does not require a running PostgreSQL instance. PostgreSQL/Flyway execution against the actual service database must be verified in the local development environment.

## Actuator

The application includes Spring Boot Actuator. The health endpoint is available at:

`http://localhost:8080/actuator/health`

## Booking domain model (R6.3)

The `Booking` entity stores the booking record and references the related customer, repair request, accepted quotation and provider using UUID identifiers. These identifiers are owned by their respective services; this service does not create cross-service database foreign keys.

The model also reserves the appointment date and time-slot fields managed by the later scheduling increment, and an optional technician identifier managed by the later assignment increment. Booking status is stored as a required string, but this task does not prescribe an initial status or status-transition vocabulary. Those business rules must be confirmed and implemented with the later booking/job workflow tasks.

The database table is created by Flyway migration `V2__create_booking_table.sql`. The JPA model does not use Hibernate schema generation in production.

## RepairJob domain model (R6.4)

A `RepairJob` represents the execution lifecycle created for a Booking. It has its own UUID identifier and a required Booking relationship. The relationship is one-to-one: a Booking can be associated with at most one RepairJob. The foreign key is local to this service's database.

The entity stores a required status string and creation/update timestamps. The project brief supplies example repair-progress statuses, but explicitly requires final transitions to be enforced by backend business rules. Therefore R6.4 does not choose an initial status or implement status transitions. The status vocabulary and lifecycle rules belong to R6.8.

Inspection findings, required parts, repair actions, completion reports, costs and warranty details are deferred to the inspection and completion tasks; they are not flattened into the RepairJob row.
