package com.fixforward.bookingjob.repairjob;

import java.time.Instant;
import java.util.UUID;

public record RepairJobStatusResponse(
        UUID repairJobId,
        UUID bookingId,
        RepairJobStatus status,
        Instant updatedAt
) {
    public static RepairJobStatusResponse from(RepairJob repairJob) {
        return new RepairJobStatusResponse(
                repairJob.getId(),
                repairJob.getBooking().getId(),
                RepairJobStatus.valueOf(repairJob.getStatus()),
                repairJob.getUpdatedAt()
        );
    }
}
