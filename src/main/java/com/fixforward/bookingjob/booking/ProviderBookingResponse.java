package com.fixforward.bookingjob.booking;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.fixforward.bookingjob.repairjob.RepairJob;

/** Provider-visible booking and associated repair-job summary. */
public record ProviderBookingResponse(
        UUID bookingId,
        UUID repairRequestId,
        UUID quotationId,
        UUID customerId,
        UUID technicianId,
        LocalDate appointmentDate,
        String timeSlot,
        String bookingStatus,
        Instant createdAt,
        Instant updatedAt,
        RepairJobSummary repairJob) {

    public record RepairJobSummary(UUID repairJobId, String status, Instant createdAt, Instant updatedAt) {}

    public static ProviderBookingResponse from(Booking booking, RepairJob job) {
        RepairJobSummary jobSummary = job == null ? null : new RepairJobSummary(
                job.getId(), job.getStatus(), job.getCreatedAt(), job.getUpdatedAt());
        return new ProviderBookingResponse(
                booking.getId(), booking.getRepairRequestId(), booking.getQuotationId(),
                booking.getCustomerId(), booking.getTechnicianId(), booking.getAppointmentDate(),
                booking.getTimeSlot(), booking.getStatus(), booking.getCreatedAt(),
                booking.getUpdatedAt(), jobSummary);
    }
}
