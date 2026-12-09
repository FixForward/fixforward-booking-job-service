# R6.10 — Technician Inspection Records

## Source requirements

The FixForward project brief, Step 10 — Technician Inspection, specifies that the technician inspects the product and records:
- Actual symptoms.
- Inspection observations.
- Suspected fault.
- Diagnostic results.
- Required parts.
- Recommended repair.

It also states that AI-assisted diagnosis and inspection-report generation can support the technician, while human confirmation remains important.

## Implementation

- Added the `InspectionRecord` JPA entity.
- Added a repository for listing records by RepairJob in insertion order.
- Added Flyway V7 to create `inspection_records` and `inspection_record_required_parts`.
- Added create and list endpoints:
  - `POST /api/v1/repair-jobs/{repairJobId}/inspections`
  - `GET /api/v1/repair-jobs/{repairJobId}/inspections`
- Added request validation and response mapping.
- Added tests for successful creation/retrieval, invalid lifecycle state, missing required field and unknown job.
- Updated README.

## Stored data

Each record contains the six source-defined inspection details. It also stores:
- A generated record ID.
- Its RepairJob association.
- The assigned technician UUID copied from the Booking at submission time.
- Server-generated inspection timestamp.
- An ordered collection of required-part names.

The technician UUID is an external reference, not a cross-service foreign key. Provider Service remains the owner of technician profiles.

## Explicit implementation decisions

The project brief does not define API routes, field validation, record cardinality or a status precondition. This implementation therefore makes these choices explicit:

1. All six inspection fields are required, except the required-parts list may be empty.
2. Records may be appended multiple times for one RepairJob. Earlier inspection findings are not overwritten.
3. An inspection can be submitted only when the RepairJob is `INSPECTION_IN_PROGRESS`.
4. The service takes technicianId from the Booking rather than trusting a caller-supplied ID.
5. The API records technician-authored data only; it does not invoke AI or assert that a suspected fault is confirmed.

These choices can be revisited if a later shared API contract specifies different behavior.

## Migration

Flyway V7 creates:
- `inspection_records`, with a local foreign key to `repair_jobs`.
- `inspection_record_required_parts`, with ordered part names and cascading deletion when an inspection record is deleted.

No cross-service foreign keys are introduced.

## Verification status

GitHub source files were updated and reviewed. Maven compilation, H2 tests and PostgreSQL/Flyway execution have not been run in this environment and remain pending local verification.
