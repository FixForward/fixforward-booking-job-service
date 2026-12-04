# RabbitMQ Events

## `RepairJobStatusChanged` v1

The Booking and Job Service publishes this event whenever a valid RepairJob status transition is committed. The event is written to the local transactional outbox in the same database transaction as the status update and status-history entry.

| Setting | Value |
|---|---|
| Exchange | `fixforward.events` (durable topic) |
| Routing key | `repair-job.status-changed.v1` |
| Content type | `application/json` |
| Event type | `RepairJobStatusChanged` |
| Schema version | `1` |

Example payload:

```json
{
  "eventId": "2a7e4f4a-1af9-4bd5-a321-75c39edcd913",
  "eventType": "RepairJobStatusChanged",
  "schemaVersion": 1,
  "occurredAt": "2026-12-05T12:30:00Z",
  "repairJobId": "6170d214-3484-4d9e-a996-c56af173bce9",
  "bookingId": "7e7c9529-c8d9-4e44-9efc-59b38374555c",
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

The Booking and Job Service declares the shared exchange. Each consuming service owns its durable queue, binding, retry policy and dead-letter queue. Notification delivery is implemented separately under R6.12.
