package com.fixforward.bookingjob.repairjob;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface RepairJobStatusHistoryRepository
        extends JpaRepository<RepairJobStatusHistory, UUID> {

    List<RepairJobStatusHistory> findByRepairJobIdOrderByChangedAtAscIdAsc(UUID repairJobId);
}
