# RepairJob Entity — R6.4 Design Record

## Roadmap boundary

The master roadmap defines R6.4 as Design RepairJob entity. Subsequent tasks cover booking creation (R6.5), scheduling (R6.6), technician assignment (R6.7), job status management/history (R6.8–R6.9), inspection records (R6.10), events (R6.11), and repair completion (R6.14).

This task creates only the RepairJob persistence model.

## Source-backed responsibilities

The project brief assigns Booking and Job Service ownership of repair jobs, inspection records, job status history and completion workflow. It describes progress statuses including BOOKING_CONFIRMED, TECHNICIAN_ASSIGNED, TECHNICIAN_ON_THE_WAY, INSPECTION_IN_PROGRESS, REPAIR_IN_PROGRESS, REPAIR_COMPLETED and CUSTOMER_CONFIRMATION, and says final transitions must be enforced by backend business rules.

The brief also says technicians record inspection observations, suspected faults, diagnostic results, required parts, recommended repair, parts used, work performed and completion reports.

## Current RepairJob columns

| Column | Purpose | Basis |
|---|---|---|
| id | RepairJob primary key (UUID) | Persistence design |
| booking_id | One-to-one link to the Booking that initiated this repair job | Domain relationship inferred from the booking-to-repair lifecycle |
| status | Required lifecycle status string | Project brief identifies job progress status; transition rules deferred |
| created_at / updated_at | Persistence timestamps | Technical persistence design |

## Relationship and ownership

A RepairJob has a required one-to-one relationship with Booking. Both records are owned by this service and stored in its dedicated database, so a local foreign key is appropriate. A unique constraint prevents multiple RepairJob records for the same Booking.

Customer, repair request, quotation, provider, appointment and technician details remain represented by Booking. They are not duplicated in RepairJob in this increment.

## Decisions intentionally deferred

- Initial RepairJob status and allowed status transitions (R6.8).
- Status history representation (R6.9).
- Technician assignment rules (R6.7).
- Inspection records and structured inspection data (R6.10).
- Parts used, work performed, completion report, repair cost and warranty capture (R6.14).
- Event publication and downstream integrations (R6.11–R6.13).

The brief provides example status names but does not define a definitive transition graph. R6.4 therefore stores a required status string without inventing a default.

## Persistence

Flyway migration: `V3__create_repair_job_table.sql`.

The migration creates a local foreign key to `bookings(id)` and a unique constraint on `booking_id`. Production schema management remains Flyway-owned; Hibernate schema generation is confined to the isolated H2 test profile.

## Verification state

Source files are committed and reviewed on the feature branch. Maven compilation, H2 persistence test execution, PostgreSQL migration execution, and application startup have not yet been run.
