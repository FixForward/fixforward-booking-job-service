package com.fixforward.bookingjob.messaging;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Versioned downstream contract for repair completion and Product Passport history consumers. */
public record RepairCompletionEvent(
        UUID eventId,
        String eventType,
        int schemaVersion,
        Instant occurredAt,
        UUID repairJobId,
        UUID bookingId,
        UUID repairRequestId,
        UUID customerId,
        UUID providerId,
        UUID technicianId,
        String workPerformed,
        List<Part> partsUsed,
        BigDecimal repairCost,
        String currency,
        boolean warrantyApplicable,
        Integer warrantyMonths,
        String warrantyTerms,
        boolean customerConfirmed
) {
    public static final String REPORT_SUBMITTED = "RepairCompletionReportSubmitted";
    public static final String CUSTOMER_CONFIRMED = "RepairCompletionCustomerConfirmed";
    public static final int SCHEMA_VERSION = 1;
    public static final String ROUTING_KEY = "repair-job.completion.v1";

    public record Part(String partName, int quantity, BigDecimal unitCost) { }
}
