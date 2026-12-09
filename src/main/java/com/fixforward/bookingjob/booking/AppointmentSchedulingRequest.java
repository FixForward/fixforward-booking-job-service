package com.fixforward.bookingjob.booking;

import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * Appointment details selected for an existing booking.
 * The time slot remains a caller-defined label until FixForward defines a shared slot contract.
 */
public record AppointmentSchedulingRequest(
        @NotNull
        @FutureOrPresent
        LocalDate appointmentDate,

        @NotBlank
        @Size(max = 100)
        String timeSlot
) {
}
