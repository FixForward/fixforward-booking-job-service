-- R6.8: Ensure bookings created before automatic RepairJob initialization
-- also have a lifecycle record. New bookings create their RepairJob in the
-- BookingService transaction.
INSERT INTO repair_jobs (
    id,
    booking_id,
    status,
    created_at,
    updated_at
)
SELECT
    gen_random_uuid(),
    bookings.id,
    'BOOKING_CONFIRMED',
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
FROM bookings
WHERE NOT EXISTS (
    SELECT 1
    FROM repair_jobs
    WHERE repair_jobs.booking_id = bookings.id
);
