package com.fixforward.bookingjob.repairjob;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface RepairJobRepository extends JpaRepository<RepairJob, UUID> {

    Optional<RepairJob> findByBookingId(UUID bookingId);\n\n    java.util.List<RepairJob> findAllByBooking_IdIn(java.util.Collection<UUID> bookingIds);
}
