package com.fixforward.bookingjob.booking;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record AppointmentSchedulingResponse(
        UUID bookingId,
        LocalDate appointmentDate,
        String timeSlot,
        String status,
        Instant updatedAt
) {
    public static AppointmentSchedulingResponse from(Booking booking) {
        return new AppointmentSchedulingResponse(
                booking.getId(),
                booking.getAppointmentDate(),
                booking.getTimeSlot(),
                booking.getStatus(),
                booking.getUpdatedAt()
        );
    }
}
