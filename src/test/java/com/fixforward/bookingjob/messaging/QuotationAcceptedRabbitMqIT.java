package com.fixforward.bookingjob.messaging;

import com.fixforward.bookingjob.booking.Booking;
import com.fixforward.bookingjob.booking.BookingRepository;
import com.fixforward.bookingjob.quotation.QuotationAcceptedSnapshot;
import com.fixforward.bookingjob.quotation.QuotationSnapshotClient;
import com.fixforward.bookingjob.repairjob.RepairJobRepository;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@SpringBootTest(properties = {
        "spring.rabbitmq.host=localhost",
        "spring.rabbitmq.port=${RABBITMQ_TEST_PORT:5672}",
        "spring.rabbitmq.username=${RABBITMQ_USERNAME:guest}",
        "spring.rabbitmq.password=${RABBITMQ_PASSWORD:guest}",
        "spring.rabbitmq.dynamic=true",
        "fixforward.messaging.quotation-consumer-enabled=true",
        "spring.rabbitmq.listener.simple.retry.enabled=true",
        "spring.rabbitmq.listener.simple.retry.max-attempts=3"
})
@ActiveProfiles("test")
class QuotationAcceptedRabbitMqIT {

    @Autowired private RabbitTemplate rabbitTemplate;
    @Autowired private BookingRepository bookingRepository;
    @Autowired private RepairJobRepository repairJobRepository;
    @MockitoBean private QuotationSnapshotClient quotationSnapshotClient;

    @Test
    void consumesAcceptedQuotationFromRabbitAndCreatesBookingExactlyOnce() throws Exception {
        UUID eventId = UUID.randomUUID();
        UUID quotationId = UUID.randomUUID();
        UUID repairRequestId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        UUID providerId = UUID.randomUUID();

        when(quotationSnapshotClient.getAcceptedSnapshot(quotationId)).thenReturn(
                new QuotationAcceptedSnapshot(quotationId, repairRequestId, customerId, providerId,
                        "EUR", new BigDecimal("100.00"), new BigDecimal("20.00"),
                        new BigDecimal("120.00"), "ACCEPTED", Instant.now()));

        String payload = """
                {
                  "eventId": "%s",
                  "eventType": "QuotationAccepted",
                  "schemaVersion": 1,
                  "occurredAt": "%s",
                  "quotationId": "%s",
                  "repairRequestId": "%s"
                }
                """.formatted(eventId, Instant.now(), quotationId, repairRequestId);

        rabbitTemplate.convertAndSend("fixforward.events", "quotation.accepted.v1", payload);

        Booking booking = null;
        for (int attempt = 0; attempt < 100; attempt++) {
            booking = bookingRepository.findByQuotationId(quotationId).orElse(null);
            if (booking != null) break;
            Thread.sleep(50);
        }

        assertThat(booking).isNotNull();
        assertThat(booking.getCustomerId()).isEqualTo(customerId);
        assertThat(booking.getRepairRequestId()).isEqualTo(repairRequestId);
        assertThat(booking.getProviderId()).isEqualTo(providerId);
        assertThat(repairJobRepository.findByBookingId(booking.getId())).isPresent();

        // Redelivery with the same event ID is acknowledged without creating another booking/job.
        rabbitTemplate.convertAndSend("fixforward.events", "quotation.accepted.v1", payload);
        Thread.sleep(250);
        assertThat(bookingRepository.findAll().stream()
                .filter(candidate -> quotationId.equals(candidate.getQuotationId())))
                .hasSize(1);
        assertThat(repairJobRepository.findByBookingId(booking.getId())).isPresent();
    }
    @Test
    void deadLettersEventWhenAuthoritativeSnapshotDoesNotMatch() throws Exception {
        UUID eventId = UUID.randomUUID();
        UUID quotationId = UUID.randomUUID();
        UUID eventRepairRequestId = UUID.randomUUID();
        when(quotationSnapshotClient.getAcceptedSnapshot(quotationId)).thenReturn(
                new QuotationAcceptedSnapshot(quotationId, UUID.randomUUID(), UUID.randomUUID(),
                        UUID.randomUUID(), "EUR", BigDecimal.ZERO, BigDecimal.ZERO,
                        BigDecimal.ZERO, "ACCEPTED", Instant.now()));
        String payload = """
                {
                  "eventId": "%s",
                  "eventType": "QuotationAccepted",
                  "schemaVersion": 1,
                  "occurredAt": "%s",
                  "quotationId": "%s",
                  "repairRequestId": "%s"
                }
                """.formatted(eventId, Instant.now(), quotationId, eventRepairRequestId);

        rabbitTemplate.convertAndSend("fixforward.events", "quotation.accepted.v1", payload);

        Message deadLetter = null;
        for (int attempt = 0; attempt < 100; attempt++) {
            deadLetter = rabbitTemplate.receive("booking.quotation-accepted.v1.dlq");
            if (deadLetter != null) break;
            Thread.sleep(50);
        }
        assertThat(deadLetter).isNotNull();
        assertThat(bookingRepository.findByQuotationId(quotationId)).isEmpty();
    }

}
