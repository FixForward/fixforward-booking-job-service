package com.fixforward.bookingjob.repairjob;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;
import com.fixforward.bookingjob.messaging.OutboxEvent;
import com.fixforward.bookingjob.messaging.OutboxEventRepository;
import com.fixforward.bookingjob.messaging.RepairJobStatusChangedEvent;
import com.fixforward.bookingjob.messaging.RepairCompletionEvent;
import java.time.Instant;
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
    private final RepairCompletionReportRepository completionReportRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final JsonMapper jsonMapper;

    public RepairJobService(
            RepairJobRepository repairJobRepository,
            RepairJobStatusHistoryRepository statusHistoryRepository,
            InspectionRecordRepository inspectionRecordRepository,
            RepairCompletionReportRepository completionReportRepository,
            OutboxEventRepository outboxEventRepository,
            JsonMapper jsonMapper
    ) {
        this.repairJobRepository = repairJobRepository;
        this.statusHistoryRepository = statusHistoryRepository;
        this.inspectionRecordRepository = inspectionRecordRepository;
        this.completionReportRepository = completionReportRepository;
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


    @Transactional
    public RepairCompletionReportResponse submitCompletionReport(
            UUID repairJobId, UUID authenticatedTechnicianId, RepairCompletionReportRequest request
    ) {
        RepairJob repairJob = repairJobRepository.findById(repairJobId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Repair job not found"));
        if (!RepairJobStatus.REPAIR_IN_PROGRESS.name().equals(repairJob.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A completion report can only be submitted while the job is REPAIR_IN_PROGRESS");
        }
        UUID technicianId = repairJob.getBooking().getTechnicianId();
        if (technicianId == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A technician must be assigned before submitting a completion report");
        }
        if (!technicianId.equals(authenticatedTechnicianId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Only the technician assigned to this booking can submit its completion report");
        }
        if (completionReportRepository.findByRepairJobId(repairJobId).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A completion report has already been submitted for this repair job");
        }
        if (request.warrantyApplicable()
                && (request.warrantyMonths() == null || request.warrantyMonths() <= 0)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "A positive warrantyMonths value is required when warrantyApplicable is true");
        }
        if (!request.warrantyApplicable() && request.warrantyMonths() != null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "warrantyMonths must be omitted when warrantyApplicable is false");
        }
        if (request.warrantyApplicable()
                && (request.warrantyTerms() == null || request.warrantyTerms().isBlank())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "warrantyTerms is required when warrantyApplicable is true");
        }

        var parts = request.partsUsed().stream()
                .map(part -> new CompletionPart(part.partName().trim(), part.quantity(), part.unitCost()))
                .toList();
        RepairCompletionReport report = RepairCompletionReport.submit(
                repairJob, technicianId, request.workPerformed().trim(), parts,
                request.repairCost(), request.currency(), request.warrantyApplicable(),
                request.warrantyMonths(), request.warrantyTerms() == null ? null : request.warrantyTerms().trim());
        RepairCompletionReport saved = completionReportRepository.saveAndFlush(report);

        transitionStatus(repairJobId, RepairJobStatus.REPAIR_COMPLETED);
        saveCompletionEvent(saved, RepairCompletionEvent.REPORT_SUBMITTED, false);
        return RepairCompletionReportResponse.from(saved);
    }

    @Transactional
    public RepairCompletionReportResponse confirmCompletion(
            UUID repairJobId, UUID authenticatedCustomerId, CustomerCompletionConfirmationRequest request
    ) {
        RepairJob repairJob = repairJobRepository.findById(repairJobId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Repair job not found"));
        if (authenticatedCustomerId == null
                || !authenticatedCustomerId.equals(repairJob.getBooking().getCustomerId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Repair job not found");
        }
        RepairCompletionReport report = completionReportRepository.findByRepairJobId(repairJobId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT,
                        "A completion report must exist before customer confirmation"));
        if (RepairJobStatus.CUSTOMER_CONFIRMATION.name().equals(repairJob.getStatus())
                && authenticatedCustomerId.equals(report.getConfirmedByCustomerId())) {
            return RepairCompletionReportResponse.from(report);
        }
        if (!RepairJobStatus.REPAIR_COMPLETED.name().equals(repairJob.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Customer confirmation is only available after REPAIR_COMPLETED");
        }

        report.confirm(authenticatedCustomerId,
                request == null || request.notes() == null ? null : request.notes().trim());
        RepairCompletionReport saved = completionReportRepository.saveAndFlush(report);
        transitionStatus(repairJobId, RepairJobStatus.CUSTOMER_CONFIRMATION);
        saveCompletionEvent(saved, RepairCompletionEvent.CUSTOMER_CONFIRMED, true);
        return RepairCompletionReportResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public RepairCompletionReportResponse getCompletionReport(UUID repairJobId, UUID authenticatedCustomerId) {
        if (!repairJobRepository.existsById(repairJobId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Repair job not found");
        }
        RepairCompletionReport report = completionReportRepository.findByRepairJobId(repairJobId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Completion report not found"));
        if (authenticatedCustomerId == null
                || !authenticatedCustomerId.equals(report.getRepairJob().getBooking().getCustomerId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Completion report not found");
        }
        return RepairCompletionReportResponse.from(report);
    }

    private void saveCompletionEvent(RepairCompletionReport report, String eventType, boolean confirmed) {
        RepairJob job = report.getRepairJob();
        var booking = job.getBooking();
        var parts = report.getPartsUsed().stream()
                .map(part -> new RepairCompletionEvent.Part(part.getPartName(), part.getQuantity(), part.getUnitCost()))
                .toList();
        RepairCompletionEvent event = new RepairCompletionEvent(
                UUID.randomUUID(), eventType, RepairCompletionEvent.SCHEMA_VERSION, Instant.now(),
                job.getId(), booking.getId(), booking.getRepairRequestId(), booking.getCustomerId(),
                booking.getProviderId(), report.getTechnicianId(), report.getWorkPerformed(), parts,
                report.getRepairCost(), report.getCurrency(), report.isWarrantyApplicable(),
                report.getWarrantyMonths(), report.getWarrantyTerms(), confirmed);
        try {
            outboxEventRepository.save(OutboxEvent.create(
                    event.eventId(), event.eventType(), event.schemaVersion(),
                    "RepairCompletion", job.getId(), RepairCompletionEvent.ROUTING_KEY,
                    jsonMapper.writeValueAsString(event), event.occurredAt()));
        } catch (JacksonException exception) {
            throw new IllegalStateException("Could not serialize repair completion event", exception);
        }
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
