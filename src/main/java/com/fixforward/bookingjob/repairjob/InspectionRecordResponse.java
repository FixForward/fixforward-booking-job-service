package com.fixforward.bookingjob.repairjob;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record InspectionRecordResponse(
        Long id,
        UUID repairJobId,
        UUID technicianId,
        String actualSymptoms,
        String inspectionObservations,
        String suspectedFault,
        String diagnosticResults,
        List<String> requiredParts,
        String recommendedRepair,
        Instant inspectedAt
) {
    public static InspectionRecordResponse from(InspectionRecord record) {
        return new InspectionRecordResponse(
                record.getId(),
                record.getRepairJob().getId(),
                record.getTechnicianId(),
                record.getActualSymptoms(),
                record.getInspectionObservations(),
                record.getSuspectedFault(),
                record.getDiagnosticResults(),
                record.getRequiredParts(),
                record.getRecommendedRepair(),
                record.getInspectedAt()
        );
    }
}
