# RabbitMQ Events

## `RepairJobStatusChanged` v2

The Booking and Job Service publishes this event whenever a valid RepairJob status transition is committed. The event is written to the local transactional outbox in the same database transaction as the status update and status-history entry.
The established v1 routing key is retained; consumers use `schemaVersion` to distinguish v1 and v2 payloads. Version 1 remains customer-only, while version 2 includes optional provider and technician IDs.

| Setting | Value |
|---|---|
| Exchange | `fixforward.events` (durable topic) |
| Routing key | `repair-job.status-changed.v1` |
| Content type | `application/json` |
| Event type | `RepairJobStatusChanged` |
| Schema version | `2` |

Example payload:

```json
{
  "eventId": "2a7e4f4a-1af9-4bd5-a321-75c39edcd913",
  "eventType": "RepairJobStatusChanged",
  "schemaVersion": 2,
  "occurredAt": "2026-12-05T12:30:00Z",
  "repairJobId": "6170d214-3484-4d9e-a996-c56af173bce9",
  "bookingId": "7e7c9529-c8d9-4e44-9efc-59b38374555c",
  "customerId": "11111111-1111-4111-8111-111111111111",
  "providerId": "22222222-2222-4222-8222-222222222222",
  "technicianId": "33333333-3333-4333-8333-333333333333",
  "previousStatus": "BOOKING_CONFIRMED",
  "newStatus": "TECHNICIAN_ASSIGNED"
}
```

The `eventId` is unique and is also set as the AMQP message ID. Consumers must use it for deduplication because a process interruption after broker acceptance but before the outbox row is marked published can cause redelivery. Consumers must validate `eventType` and `schemaVersion` before processing.

### Publishing reliability

- The status, history and outbox row commit atomically.
- The relay publishes persistent JSON messages to `fixforward.events`.
- Publisher confirms and mandatory routing are enabled.
- An outbox row is marked published only after a positive broker acknowledgement and successful routing to at least one queue.
- Failed, negatively acknowledged, unroutable or timed-out sends remain pending and are retried on later polls.
- The relay polls up to 100 pending events per cycle.

The Booking and Job Service declares the shared exchange. Each consuming service owns its durable queue, binding, retry policy and dead-letter queue. Notification Service consumes v1 and v2, deduplicates per recipient and event, and persists in-app notifications for the customer and any provider/technician IDs present in v2. AI Service accepts both schema versions on this route and persists the customer-scoped status timeline used by its progress assistant. The cross-service E2E workflow verifies Notification's v2 delivery path.


## `QuotationAccepted` v1 (K5.12 consumer)

The Booking and Job Service consumes this event from the same shared exchange; it does not publish it.

| Setting | Value |
|---|---|
| Exchange | `fixforward.events` (durable topic) |
| Routing key | `quotation.accepted.v1` |
| Queue | `booking.quotation-accepted.v1` |
| Dead-letter exchange | `fixforward.events.dlx` |
| Dead-letter queue | `booking.quotation-accepted.v1.dlq` |
| Event type | `QuotationAccepted` |
| Schema version | `1` |

The payload carries `eventId`, `eventType`, `schemaVersion`, `occurredAt`, `quotationId` and `repairRequestId`. Booking Service authenticates to Identity Service using its own client-credentials identity and the `quotation.accepted.read` scope, then retrieves the canonical accepted-quotation snapshot from Quotation Service. Customer/provider IDs are read from that snapshot, never trusted from the event or a public booking request.

The consumer creates Booking, RepairJob, initial status history and its processed-event inbox record in one transaction. Delivery is at least once; the inbox and unique quotation booking constraint make processing idempotent. Transient failures use bounded retries; invalid payloads and authoritative 4xx responses are dead-lettered. See [K5.12 quotation integration](K5.12-quotation-integration.md).
