-- R6.5: A quotation can produce at most one booking.
-- This is a local uniqueness rule; quotation ownership remains with Quotation Service.

CREATE UNIQUE INDEX uk_bookings_quotation_id ON bookings (quotation_id);
