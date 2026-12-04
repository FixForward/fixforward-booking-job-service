package com.fixforward.bookingjob.repairjob;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record InspectionRecordRequest(
        @NotBlank @Size(max = 10000) String actualSymptoms,
        @NotBlank @Size(max = 10000) String inspectionObservations,
        @NotBlank @Size(max = 10000) String suspectedFault,
        @NotBlank @Size(max = 10000) String diagnosticResults,
        @NotNull @Size(max = 50) List<@NotBlank @Size(max = 200) String> requiredParts,
        @NotBlank @Size(max = 10000) String recommendedRepair
) {
}
