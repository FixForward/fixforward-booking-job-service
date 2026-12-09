package com.fixforward.bookingjob.booking;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record BookingResponse(
        UUID id,
        UUID customerId,
        UUID repairRequestId,
        UUID quotationId,
        UUID providerId,
        UUID technicianId,
        LocalDate appointmentDate,
        String timeSlot,
        String status,
        Instant createdAt,
        Instant updatedAt
) {
    public static BookingResponse from(Booking booking) {
        return new BookingResponse(
                booking.getId(),
                booking.getCustomerId(),
                booking.getRepairRequestId(),
                booking.getQuotationId(),
                booking.getProviderId(),
                booking.getTechnicianId(),
                booking.getAppointmentDate(),
                booking.getTimeSlot(),
                booking.getStatus(),
                booking.getCreatedAt(),
                booking.getUpdatedAt()
        );
    }
}
