package com.fixforward.bookingjob.repairjob;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record RepairCompletionReportResponse(
        UUID reportId,
        UUID repairJobId,
        UUID technicianId,
        String workPerformed,
        List<CompletionPartResponse> partsUsed,
        BigDecimal repairCost,
        String currency,
        boolean warrantyApplicable,
        Integer warrantyMonths,
        String warrantyTerms,
        Instant submittedAt,
        Instant customerConfirmedAt,
        UUID confirmedByCustomerId,
        String customerConfirmationNotes
) {
    static RepairCompletionReportResponse from(RepairCompletionReport report) {
        return new RepairCompletionReportResponse(
                report.getId(), report.getRepairJob().getId(), report.getTechnicianId(),
                report.getWorkPerformed(), report.getPartsUsed().stream().map(CompletionPartResponse::from).toList(),
                report.getRepairCost(), report.getCurrency(), report.isWarrantyApplicable(),
                report.getWarrantyMonths(), report.getWarrantyTerms(), report.getSubmittedAt(),
                report.getCustomerConfirmedAt(), report.getConfirmedByCustomerId(),
                report.getCustomerConfirmationNotes());
    }
}
