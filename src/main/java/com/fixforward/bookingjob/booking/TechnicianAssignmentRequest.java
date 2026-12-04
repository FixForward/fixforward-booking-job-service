package com.fixforward.bookingjob.booking;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

/**
 * References a technician owned by Provider Service.
 * Profile and eligibility validation belongs to the owning/integrating services.
 */
public record TechnicianAssignmentRequest(
        @NotNull UUID technicianId
) {
}
