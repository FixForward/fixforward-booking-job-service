package com.fixforward.bookingjob.repairjob;

import jakarta.validation.constraints.Size;

public record CustomerCompletionConfirmationRequest(
        @Size(max = 1000) String notes
) { }
