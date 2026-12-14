# Booking and Notification Integration — R6.12

## Contract

Booking publishes `RepairJobStatusChanged` after a valid status transition is committed. The event is inserted into Booking's transactional outbox in the same database transaction as the status and history changes.

| Setting | Value |
|---|---|
| Exchange | `fixforward.events` (durable topic) |
| Routing key | `repair-job.status-changed.v1` |
| Event type | `RepairJobStatusChanged` |
| Current schema version | `2` |
| Delivery | At least once; consumers deduplicate by `eventId` |

Version 2 contains `eventId`, `eventType`, `schemaVersion`, `occurredAt`, `repairJobId`, `bookingId`, `customerId`, optional `providerId` and `technicianId`, `previousStatus`, and `newStatus`. The recipient IDs come from persisted Booking and assignment data. The event carries identifiers, not contact details.

The routing key remains `repair-job.status-changed.v1` for compatibility. Notification Service accepts both v1 customer-only events and v2 events with optional provider and technician IDs.

## Ownership and delivery

Booking owns event production and its outbox. Notification Service owns its queue, bindings, retry/dead-letter handling, notification records, and deduplication. Booking never writes to Notification Service's database or provisions its consumer queues.

Notification Service persists one in-app `REPAIR_JOB_UPDATE` per present recipient, deduplicated by event ID and recipient type. Email delivery is separately configured and depends on recipient-contact resolution; the event itself contains no email addresses.

## Verification

- Booking's `QuotationAcceptedRabbitMqIT` verifies accepted quotation consumption, authoritative snapshot validation, booking/job creation, and duplicate delivery handling.
- `cross-service-e2e.yml` verifies a committed Booking status transition is published through RabbitMQ and persisted once for the customer, provider, and technician by Notification Service.
- Notification Service's parser and handler tests cover v1/v2 payloads, recipient mapping, and deduplication.

The cross-service workflow runs on a GitHub-hosted Linux runner with read-only repository permissions.
