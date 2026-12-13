package com.fixforward.bookingjob.booking;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.fixforward.bookingjob.repairjob.RepairJob;

/** Customer-safe booking and repair progress summary. */
public record CustomerBookingResponse(
        UUID bookingId,
        UUID repairRequestId,
        UUID quotationId,
        UUID providerId,
        UUID technicianId,
        LocalDate appointmentDate,
        String timeSlot,
        String bookingStatus,
        Instant createdAt,
        Instant updatedAt,
        RepairJobSummary repairJob) {

    public record RepairJobSummary(UUID repairJobId, String status, Instant createdAt, Instant updatedAt) {}

    public static CustomerBookingResponse from(Booking booking, RepairJob job) {
        RepairJobSummary summary = job == null ? null : new RepairJobSummary(
                job.getId(), job.getStatus(), job.getCreatedAt(), job.getUpdatedAt());
        return new CustomerBookingResponse(
                booking.getId(), booking.getRepairRequestId(), booking.getQuotationId(),
                booking.getProviderId(), booking.getTechnicianId(), booking.getAppointmentDate(),
                booking.getTimeSlot(), booking.getStatus(), booking.getCreatedAt(),
                booking.getUpdatedAt(), summary);
    }
}
