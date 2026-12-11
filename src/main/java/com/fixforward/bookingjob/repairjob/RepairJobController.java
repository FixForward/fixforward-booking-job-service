package com.fixforward.bookingjob.repairjob;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;
import java.util.List;

@RestController
@RequestMapping("/api/v1/repair-jobs")
public class RepairJobController {

    private final RepairJobService repairJobService;

    public RepairJobController(RepairJobService repairJobService) {
        this.repairJobService = repairJobService;
    }

    @PatchMapping("/{repairJobId}/status")
    public ResponseEntity<RepairJobStatusResponse> updateStatus(
            @PathVariable UUID repairJobId,
            @Valid @RequestBody RepairJobStatusRequest request
    ) {
        RepairJob repairJob = repairJobService.transitionStatus(
                repairJobId,
                request.status()
        );
        return ResponseEntity.ok(RepairJobStatusResponse.from(repairJob));
    }

    @GetMapping("/{repairJobId}/status-history")
    public ResponseEntity<List<RepairJobStatusHistoryResponse>> getStatusHistory(
            @PathVariable UUID repairJobId
    ) {
        return ResponseEntity.ok(repairJobService.getStatusHistory(repairJobId));
    }


    @PostMapping("/{repairJobId}/completion-report")
    public ResponseEntity<RepairCompletionReportResponse> submitCompletionReport(
            @PathVariable UUID repairJobId,
            @RequestHeader("X-Authenticated-Technician-Id") UUID authenticatedTechnicianId,
            @Valid @RequestBody RepairCompletionReportRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(repairJobService.submitCompletionReport(repairJobId, authenticatedTechnicianId, request));
    }

    @GetMapping("/{repairJobId}/completion-report")
    public ResponseEntity<RepairCompletionReportResponse> getCompletionReport(
            @PathVariable UUID repairJobId,
            @RequestHeader("X-Authenticated-Customer-Id") UUID authenticatedCustomerId
    ) {
        return ResponseEntity.ok(repairJobService.getCompletionReport(repairJobId, authenticatedCustomerId));
    }

    @PostMapping("/{repairJobId}/customer-confirmation")
    public ResponseEntity<RepairCompletionReportResponse> confirmCompletion(
            @PathVariable UUID repairJobId,
            @RequestHeader("X-Authenticated-Customer-Id") UUID authenticatedCustomerId,
            @RequestBody(required = false) @Valid CustomerCompletionConfirmationRequest request
    ) {
        return ResponseEntity.ok(repairJobService.confirmCompletion(
                repairJobId, authenticatedCustomerId, request));
    }

    @PostMapping("/{repairJobId}/inspections")
    public ResponseEntity<InspectionRecordResponse> createInspectionRecord(
            @PathVariable UUID repairJobId,
            @Valid @RequestBody InspectionRecordRequest request
    ) {
        InspectionRecordResponse response = repairJobService.createInspectionRecord(
                repairJobId,
                request
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{repairJobId}/inspections")
    public ResponseEntity<List<InspectionRecordResponse>> getInspectionRecords(
            @PathVariable UUID repairJobId
    ) {
        return ResponseEntity.ok(repairJobService.getInspectionRecords(repairJobId));
    }
}
