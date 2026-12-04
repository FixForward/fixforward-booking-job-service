# R6.7 — Technician Assignment

## Roadmap scope

Implement technician assignment for an existing Booking.

## API

**Method/path:** `PUT /api/v1/bookings/{bookingId}/technician`

Request:

```json
{
  "technicianId": "UUID"
}
```

The technician ID is required. Success returns HTTP `200 OK` with booking ID, provider ID, technician ID, unchanged booking status and update timestamp.

Errors:
- HTTP `400 Bad Request` when technician ID is missing or invalid.
- HTTP `404 Not Found` when the booking does not exist.

The endpoint is idempotent for the same request and supports replacing the assigned technician by submitting another technician ID.

## Implementation

- `TechnicianAssignmentRequest`: validates the required technician UUID.
- `TechnicianAssignmentResponse`: returns the booking/provider/technician references and status/timestamp.
- `BookingController`: exposes `PUT /{bookingId}/technician`.
- `BookingService.assignTechnician`: loads the booking, sets `technicianId`, and persists it.
- `BookingResponse`: includes the optional assigned technician ID.
- Existing `bookings.technician_id` column is reused; no migration is required.

## Ownership and integration boundary

The project brief assigns technician profiles, skills and availability to Provider Service and technician eligibility/matching to Matching Service. Booking and Job Service owns the assignment reference.

The current Provider Service repository exposes technician retrieval at `GET /api/providers/{providerId}/technicians/{technicianId}`, but the controller is guarded by provider-owner authorization. The Matching Service repository currently contains only a scaffold README. There is no defined service-to-service authentication or matching/assignment validation contract available to Booking and Job Service.

For that reason, this implementation stores the externally owned technician UUID without a cross-service database foreign key or duplicated technician profile. It does **not** claim to verify technician existence, provider membership, active status, skills, eligibility or availability. A later integration must call the owning service through a defined service-to-service contract and authenticate it appropriately.

## Status boundary

Technician assignment does not advance or otherwise change Booking status. Status transition rules remain R6.8.

## Tests added (not yet executed)

- Assigns a technician to an existing booking and verifies the response and persisted technician UUID.
- Rejects a missing technician ID.
- Returns 404 when the booking does not exist.

## Verification status

Source files were committed and fetched back from GitHub for source review. Maven tests and PostgreSQL runtime checks have **not** been executed through the connected GitHub tooling. Run `./mvnw test` (or `.\mvnw.cmd test` on Windows) and verify the service against local PostgreSQL during local execution.

## PR policy

No pull request was created for R6.7. The phase PR remains reserved for R6.17.
