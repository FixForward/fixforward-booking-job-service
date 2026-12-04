package com.fixforward.bookingjob.repairjob;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface RepairJobRepository extends JpaRepository<RepairJob, UUID> {

    Optional<RepairJob> findByBookingId(UUID bookingId);
}
