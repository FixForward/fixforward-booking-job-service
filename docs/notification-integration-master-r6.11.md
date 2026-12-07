# R6.11 — Notification integration contract proposal

## Status

**Proposal only — joint approval required before changing the event contract or implementing the Notification consumer.**

Master roadmap task R6.11 is “Integrate with Notification Service”. The existing phase branch already implements the producer-side RepairJobStatusChanged v1 event and transactional outbox. The Notification Service repository is currently a scaffold and has no consumer implementation.

## Existing producer contract

- Exchange: fixforward.events (durable topic)
- Event type: RepairJobStatusChanged
- Schema version: 1
- Routing key: repair-job.status-changed.v1
- Current fields: eventId, eventType, schemaVersion, occurredAt, repairJobId, bookingId, previousStatus, newStatus
- Delivery: persistent JSON with publisher confirms and mandatory routing; event intent is stored in the producer's transactional outbox.
- Delivery guarantee: at-least-once. Consumers must deduplicate using eventId.

## Integration gap

The current payload does not identify the customer who should receive a repair-progress notification. The Notification Service must not read the Booking and Job Service database, and a bookingId is not sufficient unless a separately authenticated lookup API is agreed.

The Booking aggregate already owns the customerId reference. The Notification Service should receive the recipient identifier in the event rather than query another service's database.

## Decision requested from both developers

1. Recipient field: approve adding customerId (UUID) to RepairJobStatusChanged.
2. Versioning: decide whether to add it to v1 before any consumer is released, or publish a v2 event/routing key if v1 is already treated as a released contract.
3. Notification scope: confirm whether the first consumer creates customer notifications only, or also provider/technician notifications. Additional recipient IDs should be explicitly defined rather than inferred.
4. Consumer ownership: Notification Service owns its durable queue, binding, retry and DLQ resources. The producer declares only the shared topic exchange.
5. Processing semantics: Notification Service validates event type/version, deduplicates by eventId, persists the notification before acknowledgement, and owns its retry/DLQ behavior.

## Recommended compatibility approach

If no v1 consumer has been deployed or released, add the authoritative customerId field to the v1 payload before the first consumer is implemented, then update producer and consumer tests together. If v1 is already externally consumed, retain v1 unchanged and introduce a versioned v2 event and routing key. Confirm deployment/release status before choosing.

Do not add guessed queue names, retry counts, DLQ names, or consumer concurrency settings in this producer service.

## Acceptance and verification boundary

R6.11 is not complete until:
- Kashyap and Raja approve the recipient and versioning decisions.
- The Notification Service implements its consumer under its own R7 tasks.
- Duplicate deliveries do not create duplicate notification records.
- A broker-backed integration test proves a committed RepairJob status transition reaches and is durably processed by the Notification Service.

Producer unit tests and publisher confirms alone do not prove end-to-end integration.