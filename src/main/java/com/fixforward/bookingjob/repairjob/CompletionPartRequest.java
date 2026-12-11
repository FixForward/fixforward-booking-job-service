package com.fixforward.bookingjob.repairjob;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record CompletionPartRequest(
        @NotBlank @Size(max = 200) String partName,
        @Positive int quantity,
        @NotNull @DecimalMin("0.00") BigDecimal unitCost
) { }
