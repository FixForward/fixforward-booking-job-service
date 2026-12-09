# R6.8 — Repair Job Status Management

## Source requirements

The FixForward project brief's repair progress example lists:
- `BOOKING_CONFIRMED`
- `TECHNICIAN_ASSIGNED`
- `TECHNICIAN_ON_THE_WAY`
- `INSPECTION_IN_PROGRESS`
- `REPAIR_IN_PROGRESS`
- `REPAIR_COMPLETED`
- `CUSTOMER_CONFIRMATION`

It explicitly states that final status transitions must be enforced by backend business rules. The brief does not define a complete transition graph.

## Implementation decision

This service adopts the statuses in the exact listed order as a strict linear progression. A transition is accepted only when the requested status is the immediate next status. This prevents skipped, backward, repeated and post-terminal transitions.

This strict linear graph is an implementation decision based on the brief's example order, not a verbatim transition table from the source. If the business later requires alternate paths (for example cancellation, technician reassignment, failed inspection, or customer rejection), those must be specified and added explicitly rather than bypassing validation.

## Lifecycle initialization

Creating a Booking now creates its associated RepairJob in the same database transaction. The initial RepairJob status is `BOOKING_CONFIRMED`, following the first value in the project brief's progress example. Flyway migration V5 backfills a RepairJob for any pre-existing Booking that does not yet have one. This ensures existing and newly created bookings have a job whose lifecycle can be advanced.

Booking.status remains a separate booking field. R6.8 changes RepairJob.status only.

## API

**Method/path:** `PATCH /api/v1/repair-jobs/{repairJobId}/status`

Request:

```json
{
  "status": "TECHNICIAN_ASSIGNED"
}
```

Allowed values are the seven statuses listed above. A successful response contains repairJobId, bookingId, status and updatedAt.

HTTP outcomes:
- `200 OK`: immediate next transition accepted.
- `400 Bad Request`: missing or unknown status value.
- `404 Not Found`: repair job does not exist.
- `409 Conflict`: skipped, backward, repeated, terminal or otherwise invalid transition.

The transition to `TECHNICIAN_ASSIGNED` additionally requires a non-null technician UUID on the associated Booking. The UUID's existence, provider membership, active state, skills and availability are not validated here; see R6.7's documented cross-service boundary.

Technician assignment and status advancement are deliberately separate operations. The caller first uses the R6.7 booking technician assignment endpoint and then advances the RepairJob status.

## Files

- `RepairJobStatus.java`: source status values and strict next-state rule.
- `RepairJobStatusRequest.java`: request validation.
- `RepairJobStatusResponse.java`: API response.
- `RepairJobService.java`: transition validation and persistence.
- `RepairJobController.java`: status endpoint.
- Updated `BookingService.java`: creates the initial RepairJob atomically with a Booking.
- `V5__backfill_repair_jobs_for_existing_bookings.sql`: backfills missing lifecycle records for bookings already in the database; no table shape change is required.
- Expanded `BookingJobServiceApplicationTests.java`.
- Updated README.

No schema migration is required: the existing RepairJob status column already stores the state string.

## Tests added (not yet executed)

- Booking creation creates a RepairJob with initial status BOOKING_CONFIRMED.
- TECHNICIAN_ASSIGNED is rejected until the Booking has a technician UUID.
- Valid sequential transitions are accepted and persisted.
- Skipped transitions are rejected without changing persisted status.
- Unknown repair jobs return 404.
- Unknown status values return 400.

## Verification status

Source changes have been committed and will be fetched back from GitHub for review. Maven tests and PostgreSQL runtime checks have not been executed through the connected GitHub tooling.

## PR policy

No PR is created for R6.8. The phase PR remains reserved for R6.17.
