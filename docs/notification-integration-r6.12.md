# Notification Service Integration — R6.12

## Scope and ownership

The Booking and Job Service is the producer of repair-job progress events. The Notification Service owns notification records, event consumers, email and in-app delivery, templates, delivery tracking and retry handling.

The Booking and Job Service must not write to the Notification Service database or create its queue, retry policy or dead-letter queue. The consuming service owns those resources.

## Current producer contract

The producer currently publishes `RepairJobStatusChanged` schema version `1` to the durable topic exchange `fixforward.events` using routing key `repair-job.status-changed.v1`.

The event contains:

- `eventId` — unique event identifier and AMQP message ID
- `eventType` and `schemaVersion` — consumer contract validation
- `occurredAt` — transition time
- `repairJobId` and `bookingId` — aggregate references
- `previousStatus` and `newStatus` — committed status transition

The producer writes the event to its transactional outbox in the same database transaction as the status and history updates. Consumers must treat delivery as at-least-once and deduplicate by `eventId`.

## Integration gap identified before consumer implementation

The current event does not contain a recipient identifier. The Notification Service does not own the Booking database and must not read it directly. A `bookingId` alone is therefore insufficient for the Notification Service to determine which customer should receive a progress notification without introducing a separate service API dependency.

The Booking entity already owns the `customerId` reference. The proposed producer-contract change is to include that customer identifier in the status event before the Notification consumer is implemented. This is a proposed schema decision, not yet an approved change: the joint event payload and versioning tasks (J2.5–J2.7 in the joint task list) must confirm the final schema and compatibility rule first.

No queue name, binding name, retry queue, dead-letter queue or consumer concurrency setting is prescribed here. Those are joint RabbitMQ decisions and Notification Service implementation details; they must not be guessed by the producer.

## Consumer responsibilities for the Notification Service

When the cross-service contract is approved, the Notification Service consumer should:

1. Bind its own durable queue to `fixforward.events` with the approved routing key.
2. Validate `eventType` and `schemaVersion` before handling a message.
3. Deduplicate using `eventId`, including across redelivery and consumer restart.
4. Persist the notification record before acknowledging successful processing.
5. Apply its own retry and dead-letter handling for transient and permanent failures.
6. Use the approved recipient identifier to create customer-facing progress notifications.
7. Avoid treating an event as a request to mutate Booking or RepairJob data.

## Completion boundary

R6.11 producer publishing is implemented and its publisher unit tests have passed. That does not prove end-to-end delivery to a Notification consumer.

R6.12 can be considered integrated only after:
- J2.5–J2.7 confirm the exchange, queue/binding ownership, event naming, payload and versioning/idempotency rules;
- the Notification Service implements its R7.4–R7.5 consumer against that approved contract; and
- an integration test verifies that a committed repair-job transition reaches the Notification Service and is processed idempotently.

Until those conditions are met, the Booking producer is notification-ready but the cross-service integration remains pending.
