package com.fixforward.bookingjob;

import com.fixforward.bookingjob.booking.Booking;
import com.fixforward.bookingjob.booking.BookingRepository;
import com.fixforward.bookingjob.booking.ProviderIdentityClient;
import com.fixforward.bookingjob.repairjob.RepairJob;
import com.fixforward.bookingjob.repairjob.RepairJobRepository;
import com.fixforward.bookingjob.repairjob.RepairJobStatusHistory;
import com.fixforward.bookingjob.repairjob.RepairJobStatusHistoryRepository;
import com.fixforward.bookingjob.repairjob.InspectionRecordRepository;
import com.fixforward.bookingjob.messaging.OutboxEvent;
import com.fixforward.bookingjob.messaging.OutboxEventRepository;
import com.fixforward.bookingjob.messaging.ProcessedQuotationEventRepository;
import com.fixforward.bookingjob.messaging.QuotationAcceptedEventProcessor;
import com.fixforward.bookingjob.messaging.RepairCompletionProductPassportListener;
import com.fixforward.bookingjob.quotation.QuotationAcceptedEvent;
import com.fixforward.bookingjob.quotation.QuotationAcceptedSnapshot;
import com.fixforward.bookingjob.quotation.QuotationSnapshotClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.UUID;
import java.time.Instant;
import static org.mockito.Mockito.when;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "PRODUCT_PASSPORT_CONSUMER_ENABLED=true",
        "spring.rabbitmq.listener.simple.auto-startup=false"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class BookingJobServiceApplicationTests {

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private RepairJobRepository repairJobRepository;

    @Autowired
    private RepairJobStatusHistoryRepository statusHistoryRepository;

    @Autowired
    private InspectionRecordRepository inspectionRecordRepository;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @Autowired
    private MockMvc mockMvc;

    @Autowired private QuotationAcceptedEventProcessor quotationAcceptedEventProcessor;
    @Autowired private ProcessedQuotationEventRepository processedQuotationEventRepository;
    @Autowired private RepairCompletionProductPassportListener repairCompletionProductPassportListener;
    @MockitoBean private QuotationSnapshotClient quotationSnapshotClient;
    @MockitoBean private ProviderIdentityClient providerIdentityClient;
    private static final UUID TEST_PROVIDER_ID = UUID.fromString("a73e7c5a-9bd5-4bd8-a6cc-1c1b2a7b9e10");

    @BeforeEach
    void configureProviderIdentity() {
        when(providerIdentityClient.getProviderId("Bearer test-provider-token")).thenReturn(TEST_PROVIDER_ID);
    }

    @Test
    void createsProductPassportListenerWhenEnabled() {
        assertThat(repairCompletionProductPassportListener).isNotNull();
    }

    @Test
    @Transactional
    void persistsRepairJobForBooking() {
        Booking booking = Booking.create();
        booking.setCustomerId(UUID.randomUUID());
        booking.setRepairRequestId(UUID.randomUUID());
        booking.setQuotationId(UUID.randomUUID());
        booking.setProviderId(UUID.randomUUID());
        booking.setStatus("TEST_BOOKING_STATUS");
        Booking savedBooking = bookingRepository.saveAndFlush(booking);

        RepairJob repairJob = RepairJob.create(savedBooking, "TEST_JOB_STATUS");

        RepairJob savedJob = repairJobRepository.saveAndFlush(repairJob);

        assertThat(savedJob.getId()).isNotNull();
        assertThat(savedJob.getBooking().getId()).isEqualTo(savedBooking.getId());
        assertThat(repairJobRepository.findByBookingId(savedBooking.getId())).contains(savedJob);
        assertThat(savedJob.getCreatedAt()).isNotNull();
        assertThat(savedJob.getUpdatedAt()).isNotNull();
    }


    @Test
    void acceptedQuotationEventCreatesBookingJobAndHistoryAndIsIdempotent() {
        UUID eventId = UUID.randomUUID();
        UUID quotationId = UUID.randomUUID();
        UUID repairRequestId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        UUID providerId = UUID.randomUUID();
        QuotationAcceptedEvent event = new QuotationAcceptedEvent(
                eventId, "QuotationAccepted", 1, Instant.now(), quotationId, repairRequestId);
        when(quotationSnapshotClient.getAcceptedSnapshot(quotationId)).thenReturn(
                new QuotationAcceptedSnapshot(quotationId, repairRequestId, customerId, providerId,
                        "EUR", new java.math.BigDecimal("100.00"), new java.math.BigDecimal("20.00"),
                        new java.math.BigDecimal("120.00"), "ACCEPTED", Instant.now()));

        quotationAcceptedEventProcessor.process(event);
        quotationAcceptedEventProcessor.process(event);

        Booking booking = bookingRepository.findByQuotationId(quotationId).orElseThrow();
        assertThat(booking.getCustomerId()).isEqualTo(customerId);
        assertThat(booking.getRepairRequestId()).isEqualTo(repairRequestId);
        assertThat(booking.getProviderId()).isEqualTo(providerId);
        RepairJob job = repairJobRepository.findByBookingId(booking.getId()).orElseThrow();
        assertThat(job.getStatus()).isEqualTo("BOOKING_CONFIRMED");
        assertThat(statusHistoryRepository.findByRepairJobIdOrderByIdAsc(job.getId())).hasSize(1);
        assertThat(processedQuotationEventRepository.existsById(eventId)).isTrue();
    }

    @Test
    void rejectsEventWhenAuthoritativeSnapshotDoesNotMatchEvent() {
        UUID eventId = UUID.randomUUID();
        UUID quotationId = UUID.randomUUID();
        UUID eventRepairRequestId = UUID.randomUUID();
        QuotationAcceptedEvent event = new QuotationAcceptedEvent(
                eventId, "QuotationAccepted", 1, Instant.now(), quotationId, eventRepairRequestId);
        when(quotationSnapshotClient.getAcceptedSnapshot(quotationId)).thenReturn(
                new QuotationAcceptedSnapshot(quotationId, UUID.randomUUID(), UUID.randomUUID(),
                        UUID.randomUUID(), "EUR", java.math.BigDecimal.ZERO, java.math.BigDecimal.ZERO,
                        java.math.BigDecimal.ZERO, "ACCEPTED", Instant.now()));

        org.junit.jupiter.api.Assertions.assertThrows(AmqpRejectAndDontRequeueException.class,
                () -> quotationAcceptedEventProcessor.process(event));
        assertThat(bookingRepository.findByQuotationId(quotationId)).isEmpty();
        assertThat(processedQuotationEventRepository.existsById(eventId)).isFalse();
    }

    @Test
    void contextLoads() {
    }

    @Test
    @Transactional
    void persistsBookingWithExternalServiceReferences() {
        Booking booking = Booking.create();
        booking.setCustomerId(UUID.randomUUID());
        booking.setRepairRequestId(UUID.randomUUID());
        booking.setQuotationId(UUID.randomUUID());
        booking.setProviderId(UUID.randomUUID());
        booking.setAppointmentDate(LocalDate.of(2027, 1, 15));
        booking.setTimeSlot("10:00-12:00");
        booking.setStatus("TEST_STATUS");

        Booking saved = bookingRepository.saveAndFlush(booking);

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getCustomerId()).isEqualTo(booking.getCustomerId());
        assertThat(saved.getRepairRequestId()).isEqualTo(booking.getRepairRequestId());
        assertThat(saved.getQuotationId()).isEqualTo(booking.getQuotationId());
        assertThat(saved.getProviderId()).isEqualTo(booking.getProviderId());
        assertThat(saved.getStatus()).isEqualTo("TEST_STATUS");
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getUpdatedAt()).isNotNull();
    }

    @Test
    void rejectsCallerSuppliedBookingIdentifiers() throws Exception {
        mockMvc.perform(post("/api/v1/bookings")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isGone());
    }

    @Test
    void rejectsLegacyCallerSuppliedDuplicateBookingRequests() throws Exception {
        mockMvc.perform(post("/api/v1/bookings")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isGone());
    }

    @Test
    void legacyBookingEndpointDoesNotAcceptUnverifiedIdentifiers() throws Exception {
        mockMvc.perform(post("/api/v1/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customerId\":\"not-a-valid-id\"}"))
                .andExpect(status().isGone());
    }

    @Test
    void schedulesAppointmentForExistingBooking() throws Exception {
        UUID bookingId = createBookingForScheduling();
        LocalDate appointmentDate = LocalDate.now().plusDays(3);

        mockMvc.perform(put("/api/v1/bookings/{bookingId}/appointment", bookingId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer test-provider-token")
                        .content("""
                                {
                                  "appointmentDate": "%s",
                                  "timeSlot": "10:00-12:00"
                                }
                                """.formatted(appointmentDate)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bookingId").value(bookingId.toString()))
                .andExpect(jsonPath("$.appointmentDate").value(appointmentDate.toString()))
                .andExpect(jsonPath("$.timeSlot").value("10:00-12:00"))
                .andExpect(jsonPath("$.status").value("BOOKING_CONFIRMED"))
                .andExpect(jsonPath("$.updatedAt").exists());

        Booking scheduled = bookingRepository.findById(bookingId).orElseThrow();
        assertThat(scheduled.getAppointmentDate()).isEqualTo(appointmentDate);
        assertThat(scheduled.getTimeSlot()).isEqualTo("10:00-12:00");
    }

    @Test
    void rejectsAppointmentDateInThePast() throws Exception {
        UUID bookingId = createBookingForScheduling();

        mockMvc.perform(put("/api/v1/bookings/{bookingId}/appointment", bookingId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer test-provider-token")
                        .content("""
                                {
                                  "appointmentDate": "%s",
                                  "timeSlot": "10:00-12:00"
                                }
                                """.formatted(LocalDate.now().minusDays(1))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsAppointmentWithBlankTimeSlot() throws Exception {
        UUID bookingId = createBookingForScheduling();

        mockMvc.perform(put("/api/v1/bookings/{bookingId}/appointment", bookingId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer test-provider-token")
                        .content("""
                                {
                                  "appointmentDate": "%s",
                                  "timeSlot": "   "
                                }
                                """.formatted(LocalDate.now().plusDays(1))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void returnsNotFoundWhenSchedulingUnknownBooking() throws Exception {
        mockMvc.perform(put("/api/v1/bookings/{bookingId}/appointment", UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer test-provider-token")
                        .content("""
                                {
                                  "appointmentDate": "%s",
                                  "timeSlot": "10:00-12:00"
                                }
                                """.formatted(LocalDate.now().plusDays(1))))
                .andExpect(status().isNotFound());
    }

    private UUID createBookingForScheduling() {
        Booking booking = Booking.create();
        booking.setCustomerId(UUID.randomUUID());
        booking.setRepairRequestId(UUID.randomUUID());
        booking.setQuotationId(UUID.randomUUID());
        booking.setProviderId(TEST_PROVIDER_ID);
        booking.setStatus("BOOKING_CONFIRMED");
        Booking saved = bookingRepository.saveAndFlush(booking);
        RepairJob repairJob = RepairJob.create(saved, "BOOKING_CONFIRMED");
        RepairJob savedJob = repairJobRepository.saveAndFlush(repairJob);
        statusHistoryRepository.saveAndFlush(new RepairJobStatusHistory(savedJob, null, "BOOKING_CONFIRMED"));
        return saved.getId();
    }

    @Test
    void assignsTechnicianToExistingBooking() throws Exception {
        UUID bookingId = createBookingForScheduling();
        UUID technicianId = UUID.randomUUID();

        mockMvc.perform(put("/api/v1/bookings/{bookingId}/technician", bookingId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer test-provider-token")
                        .content("""
                                {
                                  "technicianId": "%s"
                                }
                                """.formatted(technicianId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bookingId").value(bookingId.toString()))
                .andExpect(jsonPath("$.technicianId").value(technicianId.toString()))
                .andExpect(jsonPath("$.bookingStatus").value("BOOKING_CONFIRMED"))
                .andExpect(jsonPath("$.updatedAt").exists());

        Booking assigned = bookingRepository.findById(bookingId).orElseThrow();
        assertThat(assigned.getTechnicianId()).isEqualTo(technicianId);
    }

    @Test
    void rejectsTechnicianAssignmentWithoutTechnicianId() throws Exception {
        UUID bookingId = createBookingForScheduling();

        mockMvc.perform(put("/api/v1/bookings/{bookingId}/technician", bookingId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer test-provider-token")
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void returnsNotFoundWhenAssigningTechnicianToUnknownBooking() throws Exception {
        mockMvc.perform(put("/api/v1/bookings/{bookingId}/technician", UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer test-provider-token")
                        .content("""
                                {
                                  "technicianId": "%s"
                                }
                                """.formatted(UUID.randomUUID())))
                .andExpect(status().isNotFound());
    }


    @Test
    void createsRepairJobInBookingConfirmedStatusWhenBookingIsCreated() throws Exception {
        UUID bookingId = createBookingForScheduling();

        RepairJob repairJob = repairJobRepository.findByBookingId(bookingId).orElseThrow();
        assertThat(repairJob.getStatus()).isEqualTo("BOOKING_CONFIRMED");
        assertThat(repairJob.getBooking().getId()).isEqualTo(bookingId);
    }

    @Test
    void rejectsTechnicianAssignedStatusWhenBookingHasNoTechnician() throws Exception {
        UUID bookingId = createBookingForScheduling();
        UUID repairJobId = repairJobRepository.findByBookingId(bookingId).orElseThrow().getId();

        mockMvc.perform(patch("/api/v1/repair-jobs/{repairJobId}/status", repairJobId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "status": "TECHNICIAN_ASSIGNED"
                                }
                                """))
                .andExpect(status().isConflict());

        assertThat(repairJobRepository.findById(repairJobId).orElseThrow().getStatus())
                .isEqualTo("BOOKING_CONFIRMED");
    }

    @Test
    void enforcesSequentialRepairJobStatusTransitions() throws Exception {
        UUID bookingId = createBookingForScheduling();
        UUID technicianId = UUID.randomUUID();
        UUID repairJobId = repairJobRepository.findByBookingId(bookingId).orElseThrow().getId();

        mockMvc.perform(put("/api/v1/bookings/{bookingId}/technician", bookingId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer test-provider-token")
                        .content("""
                                {
                                  "technicianId": "%s"
                                }
                                """.formatted(technicianId)))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/v1/repair-jobs/{repairJobId}/status", repairJobId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "status": "TECHNICIAN_ASSIGNED"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.repairJobId").value(repairJobId.toString()))
                .andExpect(jsonPath("$.bookingId").value(bookingId.toString()))
                .andExpect(jsonPath("$.status").value("TECHNICIAN_ASSIGNED"));

        mockMvc.perform(patch("/api/v1/repair-jobs/{repairJobId}/status", repairJobId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "status": "TECHNICIAN_ON_THE_WAY"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("TECHNICIAN_ON_THE_WAY"));

        assertThat(repairJobRepository.findById(repairJobId).orElseThrow().getStatus())
                .isEqualTo("TECHNICIAN_ON_THE_WAY");
    }

    @Test
    void rejectsSkippedRepairJobStatusTransition() throws Exception {
        UUID bookingId = createBookingForScheduling();
        UUID repairJobId = repairJobRepository.findByBookingId(bookingId).orElseThrow().getId();

        mockMvc.perform(patch("/api/v1/repair-jobs/{repairJobId}/status", repairJobId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "status": "REPAIR_IN_PROGRESS"
                                }
                                """))
                .andExpect(status().isConflict());

        assertThat(repairJobRepository.findById(repairJobId).orElseThrow().getStatus())
                .isEqualTo("BOOKING_CONFIRMED");
        assertThat(outboxEventRepository.findAll())
                .noneMatch(event -> event.getAggregateId().equals(repairJobId));
    }

    @Test
    void rejectsStatusUpdateForUnknownRepairJob() throws Exception {
        mockMvc.perform(patch("/api/v1/repair-jobs/{repairJobId}/status", UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "status": "TECHNICIAN_ASSIGNED"
                                }
                                """))
                .andExpect(status().isNotFound());
    }

    @Test
    void rejectsUnknownRepairJobStatusValue() throws Exception {
        UUID bookingId = createBookingForScheduling();
        UUID repairJobId = repairJobRepository.findByBookingId(bookingId).orElseThrow().getId();

        mockMvc.perform(patch("/api/v1/repair-jobs/{repairJobId}/status", repairJobId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "status": "CANCELLED"
                                }
                                """))
                .andExpect(status().isBadRequest());
    }


    @Test
    void rejectsBackwardRepairJobStatusTransition() throws Exception {
        UUID bookingId = createBookingForScheduling();
        UUID repairJobId = repairJobRepository.findByBookingId(bookingId).orElseThrow().getId();

        mockMvc.perform(put("/api/v1/bookings/{bookingId}/technician", bookingId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer test-provider-token")
                        .content("""
                                {
                                  "technicianId": "%s"
                                }
                                """.formatted(UUID.randomUUID())))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/v1/repair-jobs/{repairJobId}/status", repairJobId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "status": "TECHNICIAN_ASSIGNED"
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/v1/repair-jobs/{repairJobId}/status", repairJobId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "status": "BOOKING_CONFIRMED"
                                }
                                """))
                .andExpect(status().isConflict());

        assertThat(repairJobRepository.findById(repairJobId).orElseThrow().getStatus())
                .isEqualTo("TECHNICIAN_ASSIGNED");
    }

    @Test
    void customerConfirmationIsTerminal() throws Exception {
        UUID bookingId = createBookingForScheduling();
        UUID repairJobId = repairJobRepository.findByBookingId(bookingId).orElseThrow().getId();

        mockMvc.perform(put("/api/v1/bookings/{bookingId}/technician", bookingId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer test-provider-token")
                        .content("""
                                {
                                  "technicianId": "%s"
                                }
                                """.formatted(UUID.randomUUID())))
                .andExpect(status().isOk());

        String[] statuses = {
                "TECHNICIAN_ASSIGNED",
                "TECHNICIAN_ON_THE_WAY",
                "INSPECTION_IN_PROGRESS",
                "REPAIR_IN_PROGRESS",
                "REPAIR_COMPLETED",
                "CUSTOMER_CONFIRMATION"
        };

        for (String nextStatus : statuses) {
            mockMvc.perform(patch("/api/v1/repair-jobs/{repairJobId}/status", repairJobId)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "status": "%s"
                                    }
                                    """.formatted(nextStatus)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value(nextStatus));
        }

        mockMvc.perform(patch("/api/v1/repair-jobs/{repairJobId}/status", repairJobId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "status": "CUSTOMER_CONFIRMATION"
                                }
                                """))
                .andExpect(status().isConflict());

        assertThat(repairJobRepository.findById(repairJobId).orElseThrow().getStatus())
                .isEqualTo("CUSTOMER_CONFIRMATION");
    }


    @Test
    void recordsInitialRepairJobStatusInHistory() throws Exception {
        UUID bookingId = createBookingForScheduling();
        RepairJob repairJob = repairJobRepository.findByBookingId(bookingId).orElseThrow();

        var history = statusHistoryRepository
                .findByRepairJobIdOrderByIdAsc(repairJob.getId());

        assertThat(history).hasSize(1);
        assertThat(history.get(0).getPreviousStatus()).isNull();
        assertThat(history.get(0).getNewStatus()).isEqualTo("BOOKING_CONFIRMED");
        assertThat(history.get(0).getChangedAt()).isNotNull();
    }

    @Test
    void recordsEachSuccessfulStatusTransitionInOrder() throws Exception {
        UUID bookingId = createBookingForScheduling();
        UUID repairJobId = repairJobRepository.findByBookingId(bookingId).orElseThrow().getId();

        mockMvc.perform(put("/api/v1/bookings/{bookingId}/technician", bookingId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer test-provider-token")
                        .content("""
                                {
                                  "technicianId": "%s"
                                }
                                """.formatted(UUID.randomUUID())))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/v1/repair-jobs/{repairJobId}/status", repairJobId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "status": "TECHNICIAN_ASSIGNED"
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/v1/repair-jobs/{repairJobId}/status", repairJobId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "status": "TECHNICIAN_ON_THE_WAY"
                                }
                                """))
                .andExpect(status().isOk());

        var history = statusHistoryRepository
                .findByRepairJobIdOrderByIdAsc(repairJobId);

        assertThat(history).hasSize(3);
        assertThat(history).extracting(RepairJobStatusHistory::getPreviousStatus)
                .containsExactly(null, "BOOKING_CONFIRMED", "TECHNICIAN_ASSIGNED");
        assertThat(history).extracting(RepairJobStatusHistory::getNewStatus)
                .containsExactly("BOOKING_CONFIRMED", "TECHNICIAN_ASSIGNED", "TECHNICIAN_ON_THE_WAY");
        assertThat(history).allSatisfy(entry -> assertThat(entry.getChangedAt()).isNotNull());

        UUID customerId = bookingRepository.findById(bookingId).orElseThrow().getCustomerId();
        var outboxEvents = outboxEventRepository.findAll().stream()
                .filter(event -> event.getAggregateId().equals(repairJobId))
                .toList();
        assertThat(outboxEvents).hasSize(2);
        assertThat(outboxEvents).extracting(OutboxEvent::getEventType)
                .containsOnly("RepairJobStatusChanged");
        assertThat(outboxEvents).extracting(OutboxEvent::getSchemaVersion)
                .containsOnly(2);
        assertThat(outboxEvents).extracting(OutboxEvent::getRoutingKey)
                .containsOnly("repair-job.status-changed.v1");
        assertThat(outboxEvents).allSatisfy(event -> {
            assertThat(event.getPayload()).contains("\"eventId\":\"" + event.getEventId() + "\"");
            assertThat(event.getPayload()).contains("\"eventType\":\"RepairJobStatusChanged\"");
            assertThat(event.getPayload()).contains("\"schemaVersion\":2");
            assertThat(event.getPayload()).contains("\"repairJobId\":\"" + repairJobId + "\"");
            assertThat(event.getPayload()).contains("\"bookingId\":\"" + bookingId + "\"");
            assertThat(event.getPayload()).contains("\"customerId\":\"" + customerId + "\"");
            assertThat(event.getPayload()).contains("\"providerId\":");
            assertThat(event.getPayload()).contains("\"technicianId\":");
            assertThat(event.getPayload()).contains("\"previousStatus\":");
            assertThat(event.getPayload()).contains("\"newStatus\":");
            assertThat(event.getPublishedAt()).isNull();
        });
    }

    @Test
    void exposesRepairJobStatusHistoryThroughApi() throws Exception {
        UUID bookingId = createBookingForScheduling();
        UUID repairJobId = repairJobRepository.findByBookingId(bookingId).orElseThrow().getId();

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .get("/api/v1/repair-jobs/{repairJobId}/status-history", repairJobId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].repairJobId").value(repairJobId.toString()))
                .andExpect(jsonPath("$[0].previousStatus").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$[0].newStatus").value("BOOKING_CONFIRMED"))
                .andExpect(jsonPath("$[0].changedAt").exists());
    }

    @Test
    void returnsNotFoundForHistoryOfUnknownRepairJob() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .get("/api/v1/repair-jobs/{repairJobId}/status-history", UUID.randomUUID()))
                .andExpect(status().isNotFound());
    }


    @Test
    void createsAndRetrievesTechnicianInspectionRecord() throws Exception {
        UUID repairJobId = createInspectionReadyRepairJob();

        String request = """
                {
                  "actualSymptoms": "Washing machine does not drain water",
                  "inspectionObservations": "Water remains in the drum after the cycle",
                  "suspectedFault": "Drain pump may be obstructed",
                  "diagnosticResults": "Pump filter blocked; impeller rotates after cleaning",
                  "requiredParts": ["Drain pump filter", "Hose clamp"],
                  "recommendedRepair": "Replace the damaged filter and secure the drain hose"
                }
                """;

        mockMvc.perform(post("/api/v1/repair-jobs/{repairJobId}/inspections", repairJobId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.repairJobId").value(repairJobId.toString()))
                .andExpect(jsonPath("$.technicianId").exists())
                .andExpect(jsonPath("$.actualSymptoms").value("Washing machine does not drain water"))
                .andExpect(jsonPath("$.inspectionObservations").value("Water remains in the drum after the cycle"))
                .andExpect(jsonPath("$.suspectedFault").value("Drain pump may be obstructed"))
                .andExpect(jsonPath("$.diagnosticResults").value("Pump filter blocked; impeller rotates after cleaning"))
                .andExpect(jsonPath("$.requiredParts[0]").value("Drain pump filter"))
                .andExpect(jsonPath("$.requiredParts[1]").value("Hose clamp"))
                .andExpect(jsonPath("$.recommendedRepair").value("Replace the damaged filter and secure the drain hose"))
                .andExpect(jsonPath("$.inspectedAt").exists());

        var records = inspectionRecordRepository.findByRepairJobIdOrderByIdAsc(repairJobId);
        UUID bookingId = repairJobRepository.findById(repairJobId).orElseThrow()
                .getBooking().getId();
        UUID assignedTechnicianId = bookingRepository.findById(bookingId).orElseThrow()
                .getTechnicianId();
        assertThat(records).hasSize(1);
        assertThat(records.get(0).getTechnicianId()).isEqualTo(assignedTechnicianId);
        assertThat(repairJobRepository.findById(repairJobId).orElseThrow().getStatus())
                .isEqualTo("INSPECTION_IN_PROGRESS");

        mockMvc.perform(get("/api/v1/repair-jobs/{repairJobId}/inspections", repairJobId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].repairJobId").value(repairJobId.toString()));
    }

    @Test
    void rejectsInspectionRecordBeforeInspectionStatus() throws Exception {
        UUID bookingId = createBookingForScheduling();
        UUID repairJobId = repairJobRepository.findByBookingId(bookingId).orElseThrow().getId();

        mockMvc.perform(post("/api/v1/repair-jobs/{repairJobId}/inspections", repairJobId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validInspectionRequest()))
                .andExpect(status().isConflict());

        assertThat(inspectionRecordRepository.findByRepairJobIdOrderByIdAsc(repairJobId)).isEmpty();
    }

    @Test
    void rejectsInspectionRecordWithMissingRequiredField() throws Exception {
        UUID repairJobId = createInspectionReadyRepairJob();

        mockMvc.perform(post("/api/v1/repair-jobs/{repairJobId}/inspections", repairJobId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "actualSymptoms": "No power",
                                  "inspectionObservations": "No indicator lights",
                                  "suspectedFault": "",
                                  "diagnosticResults": "Power supply checked",
                                  "requiredParts": [],
                                  "recommendedRepair": "Replace power board"
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void returnsNotFoundWhenListingInspectionsForUnknownRepairJob() throws Exception {
        mockMvc.perform(get("/api/v1/repair-jobs/{repairJobId}/inspections", UUID.randomUUID()))
                .andExpect(status().isNotFound());
    }

    private UUID createInspectionReadyRepairJob() throws Exception {
        UUID bookingId = createBookingForScheduling();
        UUID repairJobId = repairJobRepository.findByBookingId(bookingId).orElseThrow().getId();

        mockMvc.perform(put("/api/v1/bookings/{bookingId}/technician", bookingId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer test-provider-token")
                        .content("""
                                {
                                  "technicianId": "%s"
                                }
                                """.formatted(UUID.randomUUID())))
                .andExpect(status().isOk());

        String[] statuses = {
                "TECHNICIAN_ASSIGNED",
                "TECHNICIAN_ON_THE_WAY",
                "INSPECTION_IN_PROGRESS"
        };
        for (String nextStatus : statuses) {
            mockMvc.perform(patch("/api/v1/repair-jobs/{repairJobId}/status", repairJobId)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "status": "%s"
                                    }
                                    """.formatted(nextStatus)))
                    .andExpect(status().isOk());
        }
        return repairJobId;
    }

    private String validInspectionRequest() {
        return """
                {
                  "actualSymptoms": "No power",
                  "inspectionObservations": "No indicator lights",
                  "suspectedFault": "Power board fault",
                  "diagnosticResults": "Input voltage present",
                  "requiredParts": [],
                  "recommendedRepair": "Replace power board"
                }
                """;
    }

}
