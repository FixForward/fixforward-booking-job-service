# R6.6 — Appointment Scheduling

## Roadmap scope

Implement appointment scheduling for an existing Booking. The Booking entity and migration already contain `appointment_date` and `time_slot`; this task exposes and validates the scheduling workflow.

## API

**Method/path:** `PUT /api/v1/bookings/{bookingId}/appointment`

Request:

```json
{
  "appointmentDate": "YYYY-MM-DD",
  "timeSlot": "10:00-12:00"
}
```

Both properties are required. The date must be today or later. The time-slot label must be nonblank and no longer than 100 characters.

Success returns HTTP `200 OK` with:
- booking ID
- appointment date
- time-slot label
- current booking status
- updated timestamp

Errors:
- HTTP `400 Bad Request` for missing/invalid values, blank/oversized slot label, or a past date.
- HTTP `404 Not Found` when the booking does not exist.

## Implementation

- `AppointmentSchedulingRequest`: request validation using `@NotNull`, `@FutureOrPresent`, `@NotBlank`, and `@Size(max = 100)`.
- `AppointmentSchedulingResponse`: response DTO.
- `BookingController`: `PUT /{bookingId}/appointment`.
- `BookingService.scheduleAppointment`: loads the booking, checks the date boundary, updates date/time and persists.
- `BookingResponse`: booking creation representation now also includes appointment date and time slot.
- Existing database columns are reused; no schema migration is necessary.

## Design boundaries

The project brief assigns appointment date and time-slot management to Booking and Job Service. It does not define a canonical time-slot format, provider operating hours, calendar/availability API, slot capacity, or booking conflict policy. The implementation therefore treats `timeSlot` as a required caller-provided label (up to 100 characters) and does not claim to validate provider availability.

This task does not assign a technician and does not advance the booking status. Technician assignment remains R6.7 and lifecycle status management remains R6.8. The PUT operation can be repeated to update the appointment on the same booking.

## Tests added (not yet executed)

- Schedules a future appointment and verifies the response and persisted fields.
- Rejects a past appointment date.
- Rejects a blank time-slot label.
- Returns 404 for an unknown booking.

## Verification status

Source files were committed and fetched back from GitHub for source review. Maven tests and PostgreSQL runtime checks have **not** been executed through the connected GitHub tooling. Run `./mvnw test` (or `.\mvnw.cmd test` on Windows) and verify the service against the local PostgreSQL database during local execution.

## PR policy

No pull request was created for R6.6. The phase PR remains reserved for R6.17.
