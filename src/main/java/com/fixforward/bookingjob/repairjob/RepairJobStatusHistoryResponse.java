package com.fixforward.bookingjob.repairjob;

import java.time.Instant;
import java.util.UUID;

public record RepairJobStatusHistoryResponse(
        UUID id,
        UUID repairJobId,
        String previousStatus,
        String newStatus,
        Instant changedAt
) {
    public static RepairJobStatusHistoryResponse from(RepairJobStatusHistory history) {
        return new RepairJobStatusHistoryResponse(
                history.getId(),
                history.getRepairJob().getId(),
                history.getPreviousStatus(),
                history.getNewStatus(),
                history.getChangedAt()
        );
    }
}
