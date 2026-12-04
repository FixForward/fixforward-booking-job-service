package com.fixforward.bookingjob.repairjob;

import jakarta.validation.constraints.NotNull;

public record RepairJobStatusRequest(
        @NotNull RepairJobStatus status
) {
}
