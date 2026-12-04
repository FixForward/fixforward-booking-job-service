package com.fixforward.bookingjob.repairjob;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@Service
public class RepairJobService {

    private final RepairJobRepository repairJobRepository;

    public RepairJobService(RepairJobRepository repairJobRepository) {
        this.repairJobRepository = repairJobRepository;
    }

    @Transactional
    public RepairJob transitionStatus(UUID repairJobId, RepairJobStatus requestedStatus) {
        RepairJob repairJob = repairJobRepository.findById(repairJobId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Repair job not found"
                ));

        RepairJobStatus currentStatus;
        try {
            currentStatus = RepairJobStatus.valueOf(repairJob.getStatus());
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Repair job has an unsupported current status"
            );
        }

        if (currentStatus.next() != requestedStatus) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Invalid repair job status transition from "
                            + currentStatus + " to " + requestedStatus
            );
        }

        if (requestedStatus == RepairJobStatus.TECHNICIAN_ASSIGNED
                && repairJob.getBooking().getTechnicianId() == null) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A technician must be assigned to the booking before the job can enter TECHNICIAN_ASSIGNED"
            );
        }

        repairJob.setStatus(requestedStatus.name());
        return repairJobRepository.saveAndFlush(repairJob);
    }
}
