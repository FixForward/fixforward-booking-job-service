package com.fixforward.bookingjob.booking;

import java.time.Instant;
import java.util.UUID;

public record TechnicianAssignmentResponse(
        UUID bookingId,
        UUID providerId,
        UUID technicianId,
        String bookingStatus,
        Instant updatedAt
) {
    public static TechnicianAssignmentResponse from(Booking booking) {
        return new TechnicianAssignmentResponse(
                booking.getId(),
                booking.getProviderId(),
                booking.getTechnicianId(),
                booking.getStatus(),
                booking.getUpdatedAt()
        );
    }
}
