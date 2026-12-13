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
- RabbitMQ 4 for quotation consumption and repair-job event publishing (provided by the shared infrastructure repository)
- Docker Desktop (if PostgreSQL and RabbitMQ are started through the shared infrastructure repository)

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

The initial R6.2 migration establishes the Flyway migration baseline only. Booking and RepairJob tables are introduced by their dedicated entity tasks. R6.5 adds a unique quotation constraint through a new migration rather than rewriting an earlier migration. R6.9 adds an append-only repair-job status history table and seeds a baseline entry for existing jobs. R6.10 adds technician inspection records and their ordered required-parts collection.

## Run locally

Start PostgreSQL and RabbitMQ first, then run:

```powershell
.\mvnw.cmd spring-boot:run
```

The application starts on HTTP port 8086 by default. Override it with `SERVER_PORT`.

## Run tests

```powershell
.\mvnw.cmd test
```

The test profile uses an isolated in-memory H2 database and does not require a running PostgreSQL instance. PostgreSQL/Flyway execution against the actual service database must also be verified in the local development environment.

## Actuator

The application includes Spring Boot Actuator. The health endpoint is available at:

`http://localhost:8086/actuator/health`

## Booking domain model (R6.3)

The `Booking` entity stores the booking record and references the related customer, repair request, accepted quotation and provider using UUID identifiers. These identifiers are owned by their respective services; this service does not create cross-service database foreign keys.

The model also reserves the appointment date and time-slot fields managed by R6.6, and an optional technician identifier managed by R6.7. Booking status is stored as a required string.

## Booking creation API (K5.12)

The legacy `POST /api/v1/bookings` endpoint that accepted customerId, repairRequestId, quotationId and providerId from an unauthenticated caller is disabled and returns HTTP `410 Gone`. Those identifiers are not an authoritative booking contract.

A booking is created only after the Booking Service consumes a valid `QuotationAccepted.v1` event from Quotation Service, obtains a dedicated Identity Service client-credentials token, and retrieves the accepted quotation's canonical snapshot. The consumer verifies the event against that snapshot and creates Booking, RepairJob and the initial status-history row atomically. See [K5.12 integration contract](docs/K5.12-quotation-integration.md).

## RepairJob domain model (R6.4)

A `RepairJob` represents the execution lifecycle associated with a Booking. It has its own UUID identifier and a required Booking relationship. The relationship is one-to-one: a Booking can be associated with at most one RepairJob. The foreign key is local to this service's database.

The entity stores a required status string and creation/update timestamps. The project brief supplies example repair-progress statuses, but explicitly requires final transitions to be enforced by backend business rules. R6.4 does not choose an initial RepairJob status or implement status transitions; those rules belong to R6.8.

Inspection findings, required parts, repair actions, completion reports, costs and warranty details are deferred to the inspection and completion tasks; they are not flattened into the RepairJob row.


## Appointment scheduling API (R6.6)

Schedule or update the appointment for an existing booking:

`PUT /api/v1/bookings/{bookingId}/appointment`

Request body:

```json
{
  "appointmentDate": "YYYY-MM-DD",
  "timeSlot": "10:00-12:00"
}
```

Both fields are required. The appointment date must be today or a future date; a past date or blank time-slot label returns HTTP `400 Bad Request`. A booking ID that does not exist returns HTTP `404 Not Found`. A successful update returns HTTP `200 OK` with the booking ID, scheduled date, time-slot label, current booking status and update timestamp.

The time slot is stored as a caller-provided label (maximum 100 characters). No canonical slot format, provider operating hours, availability calendar, or capacity rules are defined in the current project contract, so this task does not invent those rules. Repeating the PUT request updates the appointment details on the same booking.

Scheduling does not change the booking status and does not assign a technician. Technician assignment remains R6.7; booking/job lifecycle transitions remain R6.8.


## Technician assignment API (R6.7)

Assign or replace the technician reference on an existing booking:

`PUT /api/v1/bookings/{bookingId}/technician`

Request body:

```json
{
  "technicianId": "UUID"
}
```

The technician ID is required. A successful request returns HTTP `200 OK` with the booking ID, provider ID, assigned technician ID, unchanged booking status and update timestamp. A booking that does not exist returns HTTP `404 Not Found`; a missing technician ID returns HTTP `400 Bad Request`. Repeating the PUT request replaces the assigned technician reference.

The Booking and Job Service stores only the external technician UUID in `bookings.technician_id`. It does not create a cross-service foreign key or copy technician profile data.

**Cross-service validation is not yet implemented.** Provider Service owns technician profiles, active status, skills and availability. Its current technician retrieval endpoint is provider-scoped and protected by provider-owner authorization. Matching Service owns technician eligibility and matching results, but its repository currently contains only a scaffold README. No service-to-service authentication and validation contract is currently available to this service. Consequently, this endpoint does not claim to verify that the technician exists, belongs to the booking's provider, is active, eligible or available. That validation must be integrated against the owning services once their service-to-service contract is defined.

Technician assignment does not change booking status. Job status management remains R6.8.


## Repair job status management API (R6.8)

A RepairJob is created in the same database transaction as its Booking. Its initial status is `BOOKING_CONFIRMED`. Flyway migration V5 also backfills a RepairJob for any pre-existing Booking that does not yet have one.

Advance the status with:

`PATCH /api/v1/repair-jobs/{repairJobId}/status`

Request body:

```json
{
  "status": "TECHNICIAN_ASSIGNED"
}
```

The status must be one of the project brief's repair-progress values:

1. `BOOKING_CONFIRMED`
2. `TECHNICIAN_ASSIGNED`
3. `TECHNICIAN_ON_THE_WAY`
4. `INSPECTION_IN_PROGRESS`
5. `REPAIR_IN_PROGRESS`
6. `REPAIR_COMPLETED`
7. `CUSTOMER_CONFIRMATION`

**Transition rule / implementation decision:** the project brief supplies these example values and requires backend-enforced transitions, but does not specify the complete transition graph. This service therefore adopts the listed order as a strict linear sequence. Only the immediate next status is accepted. Skipped, backward, repeated and post-terminal transitions return HTTP `409 Conflict`. Unknown status values or a missing status return HTTP `400 Bad Request`; an unknown repair job returns HTTP `404 Not Found`.

Before transitioning to `TECHNICIAN_ASSIGNED`, the associated Booking must already contain a technician UUID. The technician UUID is externally owned; its cross-service validation remains subject to the integration boundary documented under R6.7. Assigning a technician and advancing the job status are separate operations: first call the R6.7 assignment endpoint, then call this status endpoint.

A successful transition returns HTTP `200 OK` with the repair job ID, booking ID, new status and update timestamp. `Booking.status` remains the booking's own status field; this endpoint updates `RepairJob.status` only.

### Repair job status history (R6.9)

Every newly created RepairJob receives an initial history entry with a null `previousStatus` and `newStatus` of `BOOKING_CONFIRMED`. Every successful status transition appends one history entry containing the previous status, new status and change timestamp. Status and its history entry are written in the same database transaction, so a failed transition does not create a history record.

Retrieve the chronological history with:

`GET /api/v1/repair-jobs/{repairJobId}/status-history`

The endpoint returns an array of history entries (`id`, `repairJobId`, `previousStatus`, `newStatus`, `changedAt`). Entries are ordered by their database-generated insertion ID, avoiding reliance on timestamp precision for ordering. An unknown repair job returns HTTP `404 Not Found`. The history table is append-only from the service's application flow; it does not expose update or delete operations.

Flyway V6 creates the history table and adds a baseline snapshot for each existing RepairJob. Earlier transitions cannot be reconstructed because R6.8 did not persist them; the migration records only the status present when V6 is applied.


## Technician inspection records (R6.10)

The project brief's technician inspection step asks the technician to record:
- Actual symptoms.
- Inspection observations.
- Suspected fault.
- Diagnostic results.
- Required parts.
- Recommended repair.

Create an inspection record for a repair job:

`POST /api/v1/repair-jobs/{repairJobId}/inspections`

Example request:

```json
{
  "actualSymptoms": "Washing machine does not drain water",
  "inspectionObservations": "Water remains in the drum after the cycle",
  "suspectedFault": "Drain pump may be obstructed",
  "diagnosticResults": "Pump filter blocked; impeller rotates after cleaning",
  "requiredParts": ["Drain pump filter", "Hose clamp"],
  "recommendedRepair": "Replace the damaged filter and secure the drain hose"
}
```

The six inspection details are required; `requiredParts` may be an empty array when no parts are needed. The service records the assigned technician UUID from the Booking rather than accepting a caller-supplied technician identity. The UUID is a snapshot reference only; technician identity and profile remain owned by Provider Service.

An inspection can be submitted only while the RepairJob status is `INSPECTION_IN_PROGRESS`, and a technician must already be assigned. These are workflow safeguards introduced by this implementation; the project brief describes the inspection step but does not explicitly define endpoint validation rules. Invalid state returns HTTP `409 Conflict`; a missing repair job returns HTTP `404 Not Found`; invalid or missing request fields return HTTP `400 Bad Request`. A successful creation returns HTTP `201 Created`.

Retrieve inspection records with:

`GET /api/v1/repair-jobs/{repairJobId}/inspections`

The response is an array ordered by record insertion ID. Multiple inspection records are supported so that a later inspection can be recorded without overwriting an earlier technician's findings. This cardinality is an implementation choice because the project brief does not specify whether a job may have one or multiple inspections.

Inspection records are technician-authored inputs. AI-assisted diagnosis and report generation may support the technician, but this endpoint does not generate or approve diagnoses. Human confirmation remains important, as stated in the project brief.


## Repair job status events (R6.11)

The service publishes the versioned shared event `RepairJobStatusChanged` whenever a valid repair-job status transition is committed.

| Setting | Value |
|---|---|
| Exchange | `fixforward.events` (durable topic) |
| Routing key | `repair-job.status-changed.v1` (retained for route compatibility) |
| Content type | `application/json` |
| Event type | `RepairJobStatusChanged` |
| Current payload schema | `2` |

The schema-v2 flat JSON payload contains `eventId`, `eventType`, `schemaVersion`, `occurredAt`, `repairJobId`, `bookingId`, `customerId`, optional `providerId` and `technicianId`, `previousStatus` and `newStatus`. The provider and technician values are Provider Service domain-entity UUIDs, not Identity user IDs. They are included only when assigned. Raw email addresses and phone numbers are never placed on the event bus.

The Notification Service retains compatibility with schema v1 and parses schema v2. For v2 it creates recipient-specific in-app notifications for the customer and, when assigned, provider and technician. It resolves email destinations through authenticated, least-privilege Identity/Provider Service contact APIs and applies independent recipient/channel deduplication. Email delivery is enabled only when Notification Service SMTP configuration is supplied. A successful CI SMTP test proves the adapter works against its test SMTP server; it does not prove delivery through the production SMTP account.

### Transactional outbox

The status update, status-history row and outbox event are persisted in the same database transaction. This prevents a committed status transition from being separated from its event record by an application crash. Flyway V8 creates the `outbox_events` table.

A scheduled relay polls unpublished rows and publishes persistent JSON messages to the shared topic exchange. Publisher confirms and mandatory routing are enabled: the relay marks a row published only after a positive broker acknowledgement and verifies that the routing key reached at least one queue. A failed or unroutable send leaves the row pending, records the attempt and error, and retries it on a later poll. The relay processes at most 100 events per poll. If the process stops after the broker accepts a message but before the row is marked published, the event can be delivered again; consumers must therefore be idempotent and deduplicate by `eventId`.

The relay interval is configurable with `OUTBOX_POLL_DELAY_MS` (default: 1000 ms). RabbitMQ connection settings use `RABBITMQ_HOST`, `RABBITMQ_PORT`, `RABBITMQ_USERNAME` and `RABBITMQ_PASSWORD`. The service declares the shared durable topic exchange; consuming services own their queues and bindings.

## Repair completion workflow (R6.14)

A technician submits one completion report while the RepairJob is `REPAIR_IN_PROGRESS`:

`POST /api/v1/repair-jobs/{repairJobId}/completion-report`

The report records work performed, itemised parts and quantities, unit costs, total repair cost/currency, and optional repair-warranty duration and terms. The technician ID is taken from the Booking assignment, not the request. The trusted gateway must strip client-supplied `X-Authenticated-Technician-Id` and inject the verified technician UUID; the service checks it against the assigned technician. Submission persists the report, advances the job to `REPAIR_COMPLETED`, appends status history and writes a versioned completion event to the transactional outbox in the same transaction. Duplicate reports are rejected.

Retrieve the report with `GET /api/v1/repair-jobs/{repairJobId}/completion-report`. The trusted gateway injects `X-Authenticated-Customer-Id`; the service verifies Booking ownership.

The customer confirms completion with:

`POST /api/v1/repair-jobs/{repairJobId}/customer-confirmation`

The trusted API gateway must strip client-supplied `X-Authenticated-Customer-Id` headers and inject the verified customer UUID from the access token. The service checks it against the Booking's customer ID. The header is an identity propagation contract, not standalone authentication. Confirmation advances the job to `CUSTOMER_CONFIRMATION`, records customer/time/notes, appends status history and writes a second outbox event atomically. A repeated confirmation from the same customer is idempotent.

The event route is `repair-job.completion.v1` on the shared `fixforward.events` exchange. It includes the repair-request reference and full completion data so downstream integrations can update service history. **Product Passport write-through is not yet claimed as complete:** the current accepted-quotation snapshot does not include a product ID, while Product Service's existing history API requires a customer-owned product ID and customer JWT. The downstream Repair Request/Product identity resolution and trusted service-to-service write contract must be completed before the Passport history is updated. See [R6.14 workflow and event contract](docs/repair-completion-workflow-r6.14.md).


## Provider booking and job list (R9)

Providers can retrieve bookings and their associated repair-job summaries using:

`GET /api/v1/bookings/provider`

The service forwards the original signed Authorization bearer token to Provider Service `GET /api/providers/me`, which verifies the provider role and resolves the provider profile ID from the authenticated account. It does not trust a browser-supplied provider ID or provider identity header. The service returns booking IDs, repair-request and quotation references, customer reference, assigned technician, appointment details, booking status and an optional associated repair-job summary. The endpoint does not accept provider IDs in query parameters or request bodies. Direct service access must remain network-restricted to trusted infrastructure; identity headers are not an independent authentication mechanism.
The provider list forwards the original signed Authorization bearer token to Provider Service `GET /api/providers/me` to resolve the provider profile ID; it does not trust an `X-Authenticated-Provider-Id` header or browser-supplied provider ID. Provider Service must have RS256 Identity user-token validation enabled and correctly configured for the Identity JWKS URI, issuer and `fixforward-api` audience. The Booking and Job Service requires the `PROVIDER_SERVICE_URL` setting to point to Provider Service.