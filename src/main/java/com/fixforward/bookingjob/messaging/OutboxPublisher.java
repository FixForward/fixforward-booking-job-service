package com.fixforward.bookingjob.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessagePostProcessor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Component
public class OutboxPublisher {

    private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);

    private final OutboxEventRepository outboxEventRepository;
    private final RabbitTemplate rabbitTemplate;

    public OutboxPublisher(
            OutboxEventRepository outboxEventRepository,
            RabbitTemplate rabbitTemplate
    ) {
        this.outboxEventRepository = outboxEventRepository;
        this.rabbitTemplate = rabbitTemplate;
    }

    /**
     * Publishes committed outbox rows. If publishing fails, the row remains
     * pending and is retried on a later poll. Consumers must deduplicate by eventId.
     */
    @Scheduled(fixedDelayString = "${fixforward.messaging.outbox-poll-delay-ms:1000}")
    @Transactional
    public void publishPendingEvents() {
        List<OutboxEvent> pendingEvents =
                outboxEventRepository.findTop100ByPublishedAtIsNullOrderByOccurredAtAscEventIdAsc();

        for (OutboxEvent event : pendingEvents) {
            try {
                MessagePostProcessor persistentJsonMessage = message -> {
                    message.getMessageProperties().setContentType("application/json");
                    message.getMessageProperties().setMessageId(event.getEventId().toString());
                    message.getMessageProperties().setDeliveryMode(MessageDeliveryMode.PERSISTENT);
                    return message;
                };

                rabbitTemplate.convertAndSend(
                        RabbitMqConfiguration.EVENTS_EXCHANGE,
                        event.getRoutingKey(),
                        event.getPayload(),
                        persistentJsonMessage
                );
                event.markPublished();
            } catch (RuntimeException exception) {
                event.recordPublishFailure(exception.getMessage());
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
