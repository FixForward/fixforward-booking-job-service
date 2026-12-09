package com.fixforward.bookingjob.repairjob;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;
import com.fixforward.bookingjob.messaging.OutboxEvent;
import com.fixforward.bookingjob.messaging.OutboxEventRepository;
import com.fixforward.bookingjob.messaging.RepairJobStatusChangedEvent;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;
import java.util.List;

@Service
public class RepairJobService {

    private final RepairJobRepository repairJobRepository;
    private final RepairJobStatusHistoryRepository statusHistoryRepository;
    private final InspectionRecordRepository inspectionRecordRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final JsonMapper jsonMapper;

    public RepairJobService(
            RepairJobRepository repairJobRepository,
            RepairJobStatusHistoryRepository statusHistoryRepository,
            InspectionRecordRepository inspectionRecordRepository,
            OutboxEventRepository outboxEventRepository,
            JsonMapper jsonMapper
    ) {
        this.repairJobRepository = repairJobRepository;
        this.statusHistoryRepository = statusHistoryRepository;
        this.inspectionRecordRepository = inspectionRecordRepository;
        this.outboxEventRepository = outboxEventRepository;
        this.jsonMapper = jsonMapper;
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
        RepairJob savedRepairJob = repairJobRepository.saveAndFlush(repairJob);
        statusHistoryRepository.saveAndFlush(new RepairJobStatusHistory(
                savedRepairJob,
                currentStatus.name(),
                requestedStatus.name()
        ));

        RepairJobStatusChangedEvent event = RepairJobStatusChangedEvent.create(
                savedRepairJob.getId(),
                savedRepairJob.getBooking().getId(),
                savedRepairJob.getBooking().getCustomerId(),
                currentStatus.name(),
                requestedStatus.name()
        );
        try {
            outboxEventRepository.save(OutboxEvent.create(
                    event.eventId(),
                    event.eventType(),
                    event.schemaVersion(),
                    "RepairJob",
                    event.repairJobId(),
                    RepairJobStatusChangedEvent.ROUTING_KEY,
                    jsonMapper.writeValueAsString(event),
                    event.occurredAt()
            ));
        } catch (JacksonException exception) {
            throw new IllegalStateException(
                    "Could not serialize RepairJobStatusChanged event",
                    exception
            );
        }

        return savedRepairJob;
    }

    @Transactional(readOnly = true)
    public List<RepairJobStatusHistoryResponse> getStatusHistory(UUID repairJobId) {
        if (!repairJobRepository.existsById(repairJobId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Repair job not found");
        }

        return statusHistoryRepository
                .findByRepairJobIdOrderByIdAsc(repairJobId)
                .stream()
                .map(RepairJobStatusHistoryResponse::from)
                .toList();
    }

    @Transactional
    public InspectionRecordResponse createInspectionRecord(
            UUID repairJobId,
            InspectionRecordRequest request
    ) {
        RepairJob repairJob = repairJobRepository.findById(repairJobId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Repair job not found"
                ));

        if (!RepairJobStatus.INSPECTION_IN_PROGRESS.name().equals(repairJob.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Inspection records can only be submitted while the repair job is INSPECTION_IN_PROGRESS"
            );
        }

        UUID technicianId = repairJob.getBooking().getTechnicianId();
        if (technicianId == null) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A technician must be assigned before an inspection can be recorded"
            );
        }

        InspectionRecord record = new InspectionRecord();
        record.setRepairJob(repairJob);
        record.setTechnicianId(technicianId);
        record.setActualSymptoms(request.actualSymptoms().trim());
        record.setInspectionObservations(request.inspectionObservations().trim());
        record.setSuspectedFault(request.suspectedFault().trim());
        record.setDiagnosticResults(request.diagnosticResults().trim());
        record.setRequiredParts(request.requiredParts().stream().map(String::trim).toList());
        record.setRecommendedRepair(request.recommendedRepair().trim());

        return InspectionRecordResponse.from(inspectionRecordRepository.saveAndFlush(record));
    }

    @Transactional(readOnly = true)
    public List<InspectionRecordResponse> getInspectionRecords(UUID repairJobId) {
        if (!repairJobRepository.existsById(repairJobId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Repair job not found");
        }

        return inspectionRecordRepository.findByRepairJobIdOrderByIdAsc(repairJobId)
                .stream()
                .map(InspectionRecordResponse::from)
                .toList();
    }
}
