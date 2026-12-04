package com.fixforward.bookingjob.repairjob;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface InspectionRecordRepository extends JpaRepository<InspectionRecord, Long> {

    List<InspectionRecord> findByRepairJobIdOrderByIdAsc(java.util.UUID repairJobId);
}
