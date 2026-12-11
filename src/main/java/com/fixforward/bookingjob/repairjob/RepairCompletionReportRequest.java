package com.fixforward.bookingjob.repairjob;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;

public record RepairCompletionReportRequest(
        @NotBlank @Size(max = 5000) String workPerformed,
        @NotNull List<@Valid CompletionPartRequest> partsUsed,
        @NotNull @DecimalMin("0.00") BigDecimal repairCost,
        @NotBlank @Pattern(regexp = "[A-Z]{3}") String currency,
        boolean warrantyApplicable,
        Integer warrantyMonths,
        @Size(max = 2000) String warrantyTerms
) { }
