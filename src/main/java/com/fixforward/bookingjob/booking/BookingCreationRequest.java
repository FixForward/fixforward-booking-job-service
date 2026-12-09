package com.fixforward.bookingjob.booking;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

/**
 * Identifiers supplied when a customer books an accepted quotation.
 * Appointment scheduling and technician assignment are handled by later workflows.
 */
public record BookingCreationRequest(
        @NotNull UUID customerId,
        @NotNull UUID repairRequestId,
        @NotNull UUID quotationId,
        @NotNull UUID providerId
) {
}
