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
import jakarta.persistence.OneToOne;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "repair_completion_reports", uniqueConstraints =
        @UniqueConstraint(name = "uk_completion_report_repair_job", columnNames = "repair_job_id"))
public class RepairCompletionReport {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "repair_job_id", nullable = false, unique = true)
    private RepairJob repairJob;

    @Column(name = "technician_id", nullable = false, updatable = false)
    private UUID technicianId;

    @Column(name = "work_performed", nullable = false, length = 5000)
    private String workPerformed;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "repair_completion_parts", joinColumns = @JoinColumn(name = "completion_report_id"))
    @OrderColumn(name = "part_order")
    private List<CompletionPart> partsUsed = new ArrayList<>();

    @Column(name = "repair_cost", nullable = false, precision = 12, scale = 2)
    private BigDecimal repairCost;

    @Column(name = "currency", nullable = false, length = 3)
    private String currency;

    @Column(name = "warranty_applicable", nullable = false)
    private boolean warrantyApplicable;

    @Column(name = "warranty_months")
    private Integer warrantyMonths;

    @Column(name = "warranty_terms", length = 2000)
    private String warrantyTerms;

    @Column(name = "submitted_at", nullable = false, updatable = false)
    private Instant submittedAt;

    @Column(name = "customer_confirmed_at")
    private Instant customerConfirmedAt;

    @Column(name = "confirmed_by_customer_id")
    private UUID confirmedByCustomerId;

    @Column(name = "customer_confirmation_notes", length = 1000)
    private String customerConfirmationNotes;

    protected RepairCompletionReport() { }

    public static RepairCompletionReport submit(RepairJob job, UUID technicianId, String workPerformed,
            List<CompletionPart> partsUsed, BigDecimal repairCost, String currency,
            boolean warrantyApplicable, Integer warrantyMonths, String warrantyTerms) {
        RepairCompletionReport report = new RepairCompletionReport();
        report.repairJob = job;
        report.technicianId = technicianId;
        report.workPerformed = workPerformed;
        report.partsUsed = new ArrayList<>(partsUsed);
        report.repairCost = repairCost;
        report.currency = currency;
        report.warrantyApplicable = warrantyApplicable;
        report.warrantyMonths = warrantyMonths;
        report.warrantyTerms = warrantyTerms;
        report.submittedAt = Instant.now();
        return report;
    }

    public void confirm(UUID customerId, String notes) {
        if (customerConfirmedAt != null) return;
        confirmedByCustomerId = customerId;
        customerConfirmationNotes = notes;
        customerConfirmedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public RepairJob getRepairJob() { return repairJob; }
    public UUID getTechnicianId() { return technicianId; }
    public String getWorkPerformed() { return workPerformed; }
    public List<CompletionPart> getPartsUsed() { return List.copyOf(partsUsed); }
    public BigDecimal getRepairCost() { return repairCost; }
    public String getCurrency() { return currency; }
    public boolean isWarrantyApplicable() { return warrantyApplicable; }
    public Integer getWarrantyMonths() { return warrantyMonths; }
    public String getWarrantyTerms() { return warrantyTerms; }
    public Instant getSubmittedAt() { return submittedAt; }
    public Instant getCustomerConfirmedAt() { return customerConfirmedAt; }
    public UUID getConfirmedByCustomerId() { return confirmedByCustomerId; }
    public String getCustomerConfirmationNotes() { return customerConfirmationNotes; }
}
