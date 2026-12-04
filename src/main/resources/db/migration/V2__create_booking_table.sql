-- R6.3: Booking persistence model.
-- Related customer, repair request, quotation, provider and technician IDs are
-- references owned by other services or later Booking Service workflows.
-- Deliberately no cross-service foreign keys are created.

CREATE TABLE bookings (
    id UUID PRIMARY KEY,
    customer_id UUID NOT NULL,
    repair_request_id UUID NOT NULL,
    quotation_id UUID NOT NULL,
    provider_id UUID NOT NULL,
    technician_id UUID,
    appointment_date DATE,
    time_slot VARCHAR(100),
    status VARCHAR(50) NOT NULL DEFAULT 'BOOKING_CONFIRMED',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_bookings_customer_id ON bookings (customer_id);
CREATE INDEX idx_bookings_provider_id ON bookings (provider_id);
CREATE INDEX idx_bookings_repair_request_id ON bookings (repair_request_id);
