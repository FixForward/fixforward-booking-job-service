-- R6.4: RepairJob aggregate linked to its Booking within this service database.
-- Job status vocabulary and transition rules are intentionally implemented later.

CREATE TABLE repair_jobs (
    id UUID PRIMARY KEY,
    booking_id UUID NOT NULL,
    status VARCHAR(50) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_repair_jobs_booking_id UNIQUE (booking_id),
    CONSTRAINT fk_repair_jobs_booking
        FOREIGN KEY (booking_id) REFERENCES bookings (id)
);
