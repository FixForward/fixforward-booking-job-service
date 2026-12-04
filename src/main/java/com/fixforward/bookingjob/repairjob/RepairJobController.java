package com.fixforward.bookingjob.repairjob;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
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
}
