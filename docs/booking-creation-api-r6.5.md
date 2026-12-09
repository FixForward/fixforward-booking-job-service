# R6.5 — Booking Creation API

## Roadmap scope

Implement the booking creation endpoint in the Booking and Job Service. This increment creates a Booking from the identifiers associated with the accepted quotation flow. Appointment scheduling and technician assignment remain separate roadmap tasks.

## Source-backed workflow

The FixForward project brief says:
- The customer compares quotations and accepts one.
- Quotation Service records acceptance and integrates with Booking and Job Service.
- Booking and Job Service owns appointment date, time slot, provider, technician assignment and booking status.
- `BOOKING_CONFIRMED` appears in the example repair-progress sequence.

The Quotation Service repository was inspected at this task's implementation time. Its only project-level content is a scaffold README describing its ownership of quotations, quotation items, charges, status, comparison and acceptance. It contains no API endpoint, DTO, event contract or acceptance-verification client.

## API contract implemented

**Endpoint:** `POST /api/v1/bookings`

Required request properties:
- `customerId`
- `repairRequestId`
- `quotationId`
- `providerId`

All values are UUIDs and are validated as non-null at the request boundary.

Successful response:
- HTTP `201 Created`
- `Location: /api/v1/bookings/{bookingId}`
- Response body containing booking ID, the four submitted references, status and timestamps.

Initial Booking status is set to `BOOKING_CONFIRMED`, based on the project brief's booking-progress example and the accepted-quotation-to-booking workflow.

## Implementation details

- `BookingCreationRequest`: validated input record.
- `BookingResponse`: API response representation; does not expose the persistence entity directly.
- `BookingController`: REST endpoint and 201 response.
- `BookingService`: creation orchestration and duplicate quotation check.
- `BookingApiExceptionHandler`: maps database integrity conflicts to HTTP 409.
- `BookingRepository.existsByQuotationId`: pre-check for an existing booking.
- Flyway `V4__unique_booking_quotation.sql`: unique database index on `quotation_id`, protecting against concurrent duplicate creation as well as ordinary retries.
- The entity mapping declares the same uniqueness rule.

## Important boundary / deferred integration

The API records the accepted quotation ID supplied by the caller. It does **not** claim to verify the quotation's accepted state remotely: the Quotation Service currently has no API/event contract in its repository. Once that contract is implemented, server-to-server verification or event-driven integration can be added without fabricating an endpoint now.

This increment does not create a RepairJob, choose appointment date/time, or assign a technician. Those responsibilities remain with their roadmap tasks.

## Tests added (not yet executed)

- Booking creation returns HTTP 201, a Location header, identifiers, `BOOKING_CONFIRMED` and timestamps.
- Reusing a quotation ID returns HTTP 409.
- Missing a required identifier returns HTTP 400.

Existing entity persistence tests remain in place.

## Verification status

GitHub source files were committed and reviewed after writing. The connected GitHub tooling cannot execute the Maven wrapper or connect to the developer's local PostgreSQL instance. Therefore these tests and the new Flyway migration have **not** been runtime-executed here. Run `./mvnw test` (or `.\mvnw.cmd test` on Windows) and start the service against the local PostgreSQL database to verify migrations before treating runtime verification as complete.

## PR policy

No pull request was created for R6.5. The phase pull request is reserved for R6.17.
