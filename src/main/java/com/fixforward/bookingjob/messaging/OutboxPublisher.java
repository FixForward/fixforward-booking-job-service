package com.fixforward.bookingjob.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessagePostProcessor;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.concurrent.TimeUnit;

@Component
public class OutboxPublisher {

    private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);

    private final OutboxEventRepository outboxEventRepository;
    private final RabbitTemplate rabbitTemplate;
    private final long confirmTimeoutMs;

    public OutboxPublisher(
            OutboxEventRepository outboxEventRepository,
            RabbitTemplate rabbitTemplate,
            @Value("${fixforward.messaging.publisher-confirm-timeout-ms:5000}")
            long confirmTimeoutMs
    ) {
        this.outboxEventRepository = outboxEventRepository;
        this.rabbitTemplate = rabbitTemplate;
        this.confirmTimeoutMs = confirmTimeoutMs;
    }

    /**
     * Publishes committed outbox rows. A row is marked published only after
     * a positive broker confirm and successful mandatory routing. If publishing
     * fails, it remains pending and is retried on a later poll. Consumers must
     * deduplicate by eventId because a process crash after broker acceptance
     * but before the database commit can still cause redelivery.
     */
    @Scheduled(fixedDelayString = "${fixforward.messaging.outbox-poll-delay-ms:1000}")
    @Transactional
    public void publishPendingEvents() {
        List<OutboxEvent> pendingEvents =
                outboxEventRepository.findTop100ByPublishedAtIsNullOrderByOccurredAtAscEventIdAsc();
        log.debug("Outbox relay poll found {} pending event(s)", pendingEvents.size());

        for (OutboxEvent event : pendingEvents) {
            try {
                MessagePostProcessor persistentJsonMessage = message -> {
                    message.getMessageProperties().setContentType("application/json");
                    message.getMessageProperties().setMessageId(event.getEventId().toString());
                    message.getMessageProperties().setDeliveryMode(MessageDeliveryMode.PERSISTENT);
                    return message;
                };
                CorrelationData correlationData =
                        new CorrelationData(event.getEventId().toString());

                rabbitTemplate.convertAndSend(
                        RabbitMqConfiguration.EVENTS_EXCHANGE,
                        event.getRoutingKey(),
                        event.getPayload(),
                        persistentJsonMessage,
                        correlationData
                );

                CorrelationData.Confirm confirm = correlationData.getFuture()
                        .get(confirmTimeoutMs, TimeUnit.MILLISECONDS);
                if (!confirm.ack()) {
                    throw new IllegalStateException(
                            "RabbitMQ negatively acknowledged event: " + confirm.reason()
                    );
                }
                if (correlationData.getReturned() != null) {
                    throw new IllegalStateException(
                            "RabbitMQ returned an unroutable event for routing key "
                                    + event.getRoutingKey()
                    );
                }

                event.markPublished();
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                event.recordPublishFailure("Interrupted while awaiting RabbitMQ publisher confirm");
                log.warn("Interrupted while publishing outbox event {}", event.getEventId());
                break;
            } catch (Exception exception) {
                String failureReason = exception.getMessage() == null
                        ? exception.getClass().getSimpleName()
                        : exception.getMessage();
                event.recordPublishFailure(failureReason);
                log.warn(
                        "Could not publish outbox event {} (attempt {}). It will be retried.",
                        event.getEventId(),
                        event.getPublishAttempts(),
                        exception
                );
            }
        }
    }
}
