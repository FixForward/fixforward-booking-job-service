package com.fixforward.bookingjob;

import com.fixforward.bookingjob.booking.Booking;
import com.fixforward.bookingjob.booking.BookingRepository;
import com.fixforward.bookingjob.messaging.OutboxEventRepository;
import com.fixforward.bookingjob.repairjob.RepairCompletionReportRepository;
import com.fixforward.bookingjob.repairjob.RepairJob;
import com.fixforward.bookingjob.repairjob.RepairJobRepository;
import com.fixforward.bookingjob.repairjob.RepairJobStatusHistoryRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RepairCompletionWorkflowTests {
    @Autowired MockMvc mockMvc;
    @Autowired BookingRepository bookingRepository;
    @Autowired RepairJobRepository repairJobRepository;
    @Autowired RepairJobStatusHistoryRepository historyRepository;
    @Autowired RepairCompletionReportRepository completionReportRepository;
    @Autowired OutboxEventRepository outboxEventRepository;

    @Test
    void submitsReportAndAdvancesJobWithPartsCostWarrantyAndOutboxEvents() throws Exception {
        Fixture fixture = createFixture("REPAIR_IN_PROGRESS");

        mockMvc.perform(post("/api/v1/repair-jobs/{id}/completion-report", fixture.jobId())
                        .header("X-Authenticated-Technician-Id", technicianHeader(fixture))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "workPerformed": "Replaced the drain pump and tested two cycles.",
                                  "partsUsed": [
                                    {"partName":"Drain pump","quantity":1,"unitCost":45.00},
                                    {"partName":"Hose clamp","quantity":2,"unitCost":3.50}
                                  ],
                                  "repairCost":75.00,
                                  "currency":"EUR",
                                  "warrantyApplicable":true,
                                  "warrantyMonths":6,
                                  "warrantyTerms":"Six-month parts and workmanship warranty."
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.repairJobId").value(fixture.jobId().toString()))
                .andExpect(jsonPath("$.technicianId").value(fixture.technicianId().toString()))
                .andExpect(jsonPath("$.partsUsed.length()").value(2))
                .andExpect(jsonPath("$.repairCost").value(75.00))
                .andExpect(jsonPath("$.warrantyMonths").value(6))
                .andExpect(jsonPath("$.customerConfirmedAt").value(org.hamcrest.Matchers.nullValue()));

        assertThat(repairJobRepository.findById(fixture.jobId()).orElseThrow().getStatus())
                .isEqualTo("REPAIR_COMPLETED");
        assertThat(historyRepository.findByRepairJobIdOrderByIdAsc(fixture.jobId()))
                .extracting(h -> h.getNewStatus()).contains("REPAIR_COMPLETED");
        assertThat(completionReportRepository.findByRepairJobId(fixture.jobId())).isPresent();
        assertThat(outboxEventRepository.findAll())
                .anySatisfy(event -> assertThat(event.getEventType()).isEqualTo("RepairJobStatusChanged"))
                .anySatisfy(event -> assertThat(event.getEventType()).isEqualTo("RepairCompletionReportSubmitted"));
    }

    @Test
    void rejectsCompletionReportOutsideRepairInProgress() throws Exception {
        Fixture fixture = createFixture("INSPECTION_IN_PROGRESS");
        mockMvc.perform(post("/api/v1/repair-jobs/{id}/completion-report", fixture.jobId())
                        .header("X-Authenticated-Technician-Id", technicianHeader(fixture))
                        .contentType(MediaType.APPLICATION_JSON).content(validReport()))
                .andExpect(status().isConflict());
        assertThat(completionReportRepository.findByRepairJobId(fixture.jobId())).isEmpty();
    }

    @Test
    void rejectsReportWithoutAssignedTechnician() throws Exception {
        Fixture fixture = createFixture("REPAIR_IN_PROGRESS", false);
        mockMvc.perform(post("/api/v1/repair-jobs/{id}/completion-report", fixture.jobId())
                        .header("X-Authenticated-Technician-Id", technicianHeader(fixture))
                        .contentType(MediaType.APPLICATION_JSON).content(validReport()))
                .andExpect(status().isConflict());
    }

    @Test
    void rejectsWarrantyWithoutPositiveDuration() throws Exception {
        Fixture fixture = createFixture("REPAIR_IN_PROGRESS");
        mockMvc.perform(post("/api/v1/repair-jobs/{id}/completion-report", fixture.jobId())
                        .header("X-Authenticated-Technician-Id", technicianHeader(fixture))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validReport().replace("\"warrantyMonths\":6", "\"warrantyMonths\":0")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsDuplicateCompletionReport() throws Exception {
        Fixture fixture = createFixture("REPAIR_IN_PROGRESS");
        mockMvc.perform(post("/api/v1/repair-jobs/{id}/completion-report", fixture.jobId())
                        .header("X-Authenticated-Technician-Id", technicianHeader(fixture))
                        .contentType(MediaType.APPLICATION_JSON).content(validReport()))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/v1/repair-jobs/{id}/completion-report", fixture.jobId())
                        .header("X-Authenticated-Technician-Id", technicianHeader(fixture))
                        .contentType(MediaType.APPLICATION_JSON).content(validReport()))
                .andExpect(status().isConflict());
    }

    @Test
    void customerMustOwnBookingToConfirmAndConfirmationAdvancesLifecycle() throws Exception {
        Fixture fixture = createFixture("REPAIR_IN_PROGRESS");
        mockMvc.perform(post("/api/v1/repair-jobs/{id}/completion-report", fixture.jobId())
                        .header("X-Authenticated-Technician-Id", technicianHeader(fixture))
                        .contentType(MediaType.APPLICATION_JSON).content(validReport()))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/repair-jobs/{id}/customer-confirmation", fixture.jobId())
                        .header("X-Authenticated-Customer-Id", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"notes\":\"Not my booking\"}"))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/v1/repair-jobs/{id}/customer-confirmation", fixture.jobId())
                        .header("X-Authenticated-Customer-Id", fixture.customerId().toString())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"notes\":\"Tested and working\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.confirmedByCustomerId").value(fixture.customerId().toString()))
                .andExpect(jsonPath("$.customerConfirmedAt").exists());

        assertThat(repairJobRepository.findById(fixture.jobId()).orElseThrow().getStatus())
                .isEqualTo("CUSTOMER_CONFIRMATION");
        assertThat(historyRepository.findByRepairJobIdOrderByIdAsc(fixture.jobId()))
                .extracting(h -> h.getNewStatus()).contains("CUSTOMER_CONFIRMATION");
        assertThat(outboxEventRepository.findAll())
                .anySatisfy(event -> assertThat(event.getEventType())
                        .isEqualTo("RepairCompletionCustomerConfirmed"));

        // A retry from the same customer is idempotent.
        mockMvc.perform(post("/api/v1/repair-jobs/{id}/customer-confirmation", fixture.jobId())
                        .header("X-Authenticated-Customer-Id", fixture.customerId().toString())
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk());
    }

    @Test
    void rejectsCompletionReportFromTechnicianOtherThanAssignedTechnician() throws Exception {
        Fixture fixture = createFixture("REPAIR_IN_PROGRESS");
        mockMvc.perform(post("/api/v1/repair-jobs/{id}/completion-report", fixture.jobId())
                        .header("X-Authenticated-Technician-Id", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON).content(validReport()))
                .andExpect(status().isForbidden());
        assertThat(completionReportRepository.findByRepairJobId(fixture.jobId())).isEmpty();
        assertThat(repairJobRepository.findById(fixture.jobId()).orElseThrow().getStatus())
                .isEqualTo("REPAIR_IN_PROGRESS");
    }

    @Test
    void completionReportCanBeRetrieved() throws Exception {
        Fixture fixture = createFixture("REPAIR_IN_PROGRESS");
        mockMvc.perform(post("/api/v1/repair-jobs/{id}/completion-report", fixture.jobId())
                        .header("X-Authenticated-Technician-Id", technicianHeader(fixture))
                        .contentType(MediaType.APPLICATION_JSON).content(validReport()))
                .andExpect(status().isCreated());
        mockMvc.perform(get("/api/v1/repair-jobs/{id}/completion-report", fixture.jobId())
                        .header("X-Authenticated-Customer-Id", fixture.customerId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.workPerformed").value("Replaced the drain pump and tested two cycles."));
    }

    private String technicianHeader(Fixture fixture) {
        return (fixture.technicianId() == null ? UUID.randomUUID() : fixture.technicianId()).toString();
    }

    private String validReport() {
        return """
                {
                  "workPerformed":"Replaced the drain pump and tested two cycles.",
                  "partsUsed":[{"partName":"Drain pump","quantity":1,"unitCost":45.00}],
                  "repairCost":75.00,
                  "currency":"EUR",
                  "warrantyApplicable":true,
                  "warrantyMonths":6,
                  "warrantyTerms":"Six-month parts and workmanship warranty."
                }
                """;
    }

    private Fixture createFixture(String status) { return createFixture(status, true); }

    private Fixture createFixture(String status, boolean assignTechnician) {
        UUID customerId = UUID.randomUUID();
        UUID technicianId = assignTechnician ? UUID.randomUUID() : null;
        Booking booking = Booking.create();
        booking.setCustomerId(customerId);
        booking.setRepairRequestId(UUID.randomUUID());
        booking.setQuotationId(UUID.randomUUID());
        booking.setProviderId(UUID.randomUUID());
        booking.setTechnicianId(technicianId);
        booking.setStatus("BOOKING_CONFIRMED");
        Booking savedBooking = bookingRepository.saveAndFlush(booking);
        RepairJob job = RepairJob.create(savedBooking, status);
        RepairJob savedJob = repairJobRepository.saveAndFlush(job);
        return new Fixture(savedJob.getId(), customerId, technicianId);
    }

    private record Fixture(UUID jobId, UUID customerId, UUID technicianId) { }
}
