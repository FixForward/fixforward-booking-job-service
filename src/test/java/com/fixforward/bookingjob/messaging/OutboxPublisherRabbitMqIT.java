package com.fixforward.bookingjob.messaging;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "spring.rabbitmq.host=localhost",
        "spring.rabbitmq.port=${RABBITMQ_TEST_PORT:5672}",
        "spring.rabbitmq.username=${RABBITMQ_USERNAME:guest}",
        "spring.rabbitmq.password=${RABBITMQ_PASSWORD:guest}",
        "spring.rabbitmq.dynamic=true",
        "spring.rabbitmq.publisher-confirm-type=correlated",
        "spring.rabbitmq.publisher-returns=true",
        "spring.rabbitmq.template.mandatory=true"
})
@ActiveProfiles("test")
class OutboxPublisherRabbitMqIT {

    @Autowired
    private OutboxEventRepository outboxRepository;

    @Autowired
    private OutboxPublisher outboxPublisher;

    @Autowired
    private RabbitTemplate rabbitTemplate;

    @Autowired
    private RabbitAdmin rabbitAdmin;

    @Autowired
    private TopicExchange eventsExchange;

    @Test
    void publishesOutboxEventOnlyAfterRabbitMqConfirmsAndRoutesIt() {
        UUID eventId = UUID.randomUUID();
        UUID repairJobId = UUID.randomUUID();
        UUID bookingId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        String routingKey = "repair-job.status-changed.v1";
        String queueName = "booking-job-outbox-it-" + UUID.randomUUID();

        rabbitAdmin.declareQueue(new Queue(queueName, true, true, true));
        rabbitAdmin.declareBinding(new Binding(
                queueName,
                Binding.DestinationType.QUEUE,
                eventsExchange.getName(),
                routingKey,
                null
        ));

        String payload = """
                {
                  "eventId":"%s",
                  "eventType":"RepairJobStatusChanged",
                  "schemaVersion":1,
                  "occurredAt":"%s",
                  "repairJobId":"%s",
                  "bookingId":"%s",
                  "customerId":"%s",
                  "previousStatus":"BOOKING_CONFIRMED",
                  "newStatus":"TECHNICIAN_ASSIGNED"
                }
                """.formatted(eventId, Instant.now(), repairJobId, bookingId, customerId);

        outboxRepository.saveAndFlush(OutboxEvent.create(
                eventId,
                "RepairJobStatusChanged",
                1,
                "RepairJob",
                repairJobId,
                routingKey,
                payload,
                Instant.now()
        ));

        outboxPublisher.publishPendingEvents();

        Message delivered = rabbitTemplate.receive(queueName, 5_000);
        assertThat(delivered).isNotNull();
        assertThat(new String(delivered.getBody(), StandardCharsets.UTF_8)).isEqualTo(payload);
        assertThat(delivered.getMessageProperties().getMessageId()).isEqualTo(eventId.toString());
        assertThat(delivered.getMessageProperties().getContentType()).isEqualTo("application/json");

        OutboxEvent published = outboxRepository.findById(eventId).orElseThrow();
        assertThat(published.getPublishedAt()).isNotNull();
        assertThat(published.getPublishAttempts()).isZero();
        assertThat(published.getLastError()).isNull();

        rabbitAdmin.deleteQueue(queueName);
    }
}
