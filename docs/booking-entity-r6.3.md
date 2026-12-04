# Booking Entity — R6.3 Design Record

## Roadmap boundary

The master roadmap defines:
- R6.3 — Design Booking entity
- R6.4 — Design RepairJob entity
- R6.5 — Implement booking creation API

This record covers the Booking persistence model only. It does not implement RepairJob, booking creation, scheduling behavior, technician assignment behavior, status transitions, or integrations.

## Source-backed responsibilities

The project brief says Booking and Job Service manages appointment date, time slot, provider, technician assignment, and booking status. It also says quotation acceptance is followed by booking creation and that the service owns bookings and scheduling.

## Current Booking columns

| Column | Purpose | Basis |
|---|---|---|
| id | Booking primary key (UUID) | Persistence design |
| customer_id | Customer associated with the booking | Domain inference from customer-owned booking workflow |
| repair_request_id | Repair request being fulfilled | Domain inference from end-to-end repair workflow |
| quotation_id | Accepted quotation that led to the booking | Domain inference from quotation acceptance preceding booking |
| provider_id | Selected provider | Project brief explicitly lists provider |
| technician_id | Optional assigned technician | Project brief explicitly lists technician assignment |
| appointment_date | Scheduled appointment date | Project brief explicitly lists appointment date |
| time_slot | Scheduled time window | Project brief explicitly lists time slot |
| status | Required booking status string | Project brief explicitly lists booking status; vocabulary is not specified |
| created_at / updated_at | Persistence timestamps | Technical persistence design |

## Cross-service ownership

Customer, repair request, quotation, and provider identifiers are stored as UUID references. No foreign keys are created to tables owned by other microservices. The project brief mandates database-per-service ownership.

## Decisions intentionally deferred

- Status values and allowed transitions.
- Whether booking cancellation/rescheduling needs additional fields.
- Appointment time-zone representation and whether a time slot should be represented as a start/end timestamp rather than a label.
- Whether customer and repair-request identifiers are mandatory for every booking variant.
- Any API-level validation and authorization rules.

These decisions must be made against the relevant service contracts before the corresponding behavior is implemented. The current entity keeps status required but does not invent a default business status.

## Persistence

Flyway migration: `V2__create_booking_table.sql`.

Hibernate schema generation is not used in the production profile. The test profile uses an isolated H2 database with schema generation for the persistence test only.

## Verification state

Source files are committed and have been reviewed on the feature branch. Maven compilation, the H2 persistence test, PostgreSQL migration execution, and application startup have not yet been run in an execution environment.
