package com.fixforward.bookingjob.repairjob;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * A technician-authored inspection snapshot for a RepairJob.
 * Multiple records may be captured over the lifetime of a job.
 */
@Entity
@Table(name = "inspection_records")
public class InspectionRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "repair_job_id", nullable = false)
    private RepairJob repairJob;

    @Column(name = "technician_id", nullable = false, updatable = false)
    private UUID technicianId;

    @Column(name = "actual_symptoms", nullable = false, columnDefinition = "TEXT")
    private String actualSymptoms;

    @Column(name = "inspection_observations", nullable = false, columnDefinition = "TEXT")
    private String inspectionObservations;

    @Column(name = "suspected_fault", nullable = false, columnDefinition = "TEXT")
    private String suspectedFault;

    @Column(name = "diagnostic_results", nullable = false, columnDefinition = "TEXT")
    private String diagnosticResults;

    @ElementCollection
    @CollectionTable(
            name = "inspection_record_required_parts",
            joinColumns = @JoinColumn(name = "inspection_record_id")
    )
    @OrderColumn(name = "part_order")
    @Column(name = "part_name", nullable = false, length = 200)
    private List<String> requiredParts = new ArrayList<>();

    @Column(name = "recommended_repair", nullable = false, columnDefinition = "TEXT")
    private String recommendedRepair;

    @Column(name = "inspected_at", nullable = false, updatable = false)
    private Instant inspectedAt;

    protected InspectionRecord() {
    }

    public void setRepairJob(RepairJob repairJob) {
        this.repairJob = repairJob;
    }

    public void setTechnicianId(UUID technicianId) {
        this.technicianId = technicianId;
    }

    public void setActualSymptoms(String actualSymptoms) {
        this.actualSymptoms = actualSymptoms;
    }

    public void setInspectionObservations(String inspectionObservations) {
        this.inspectionObservations = inspectionObservations;
    }

    public void setSuspectedFault(String suspectedFault) {
        this.suspectedFault = suspectedFault;
    }

    public void setDiagnosticResults(String diagnosticResults) {
        this.diagnosticResults = diagnosticResults;
    }

    public void setRequiredParts(List<String> requiredParts) {
        this.requiredParts = requiredParts == null ? new ArrayList<>() : new ArrayList<>(requiredParts);
    }

    public void setRecommendedRepair(String recommendedRepair) {
        this.recommendedRepair = recommendedRepair;
    }

    @PrePersist
    void onCreate() {
        if (inspectedAt == null) {
            inspectedAt = Instant.now();
        }
    }

    public Long getId() {
        return id;
    }

    public RepairJob getRepairJob() {
        return repairJob;
    }

    public UUID getTechnicianId() {
        return technicianId;
    }

    public String getActualSymptoms() {
        return actualSymptoms;
    }

    public String getInspectionObservations() {
        return inspectionObservations;
    }

    public String getSuspectedFault() {
        return suspectedFault;
    }

    public String getDiagnosticResults() {
        return diagnosticResults;
    }

    public List<String> getRequiredParts() {
        return List.copyOf(requiredParts);
    }

    public String getRecommendedRepair() {
        return recommendedRepair;
    }

    public Instant getInspectedAt() {
        return inspectedAt;
    }
}
