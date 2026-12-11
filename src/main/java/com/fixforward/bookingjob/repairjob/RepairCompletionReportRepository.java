package com.fixforward.bookingjob.repairjob;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;

public interface RepairCompletionReportRepository extends JpaRepository<RepairCompletionReport, UUID> {
    Optional<RepairCompletionReport> findByRepairJobId(UUID repairJobId);
}
