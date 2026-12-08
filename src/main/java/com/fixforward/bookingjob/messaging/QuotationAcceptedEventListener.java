package com.fixforward.bookingjob.messaging;

import com.fixforward.bookingjob.quotation.QuotationAcceptedEvent;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Component
@ConditionalOnProperty(name = "fixforward.messaging.quotation-consumer-enabled", havingValue = "true", matchIfMissing = true)
public class QuotationAcceptedEventListener {
    public static final String QUEUE = "booking.quotation-accepted.v1";
    private final ObjectMapper objectMapper;
    private final QuotationAcceptedEventProcessor processor;
    private final RabbitTemplate rabbitTemplate;

    public QuotationAcceptedEventListener(ObjectMapper objectMapper,
            QuotationAcceptedEventProcessor processor, RabbitTemplate rabbitTemplate) {
        this.objectMapper = objectMapper;
        this.processor = processor;
        this.rabbitTemplate = rabbitTemplate;
    }

    @RabbitListener(queues = QUEUE)
    public void onMessage(Message message) {
        final QuotationAcceptedEvent event;
        try {
            event = objectMapper.readValue(message.getBody(), QuotationAcceptedEvent.class);
        } catch (Exception exception) {
            deadLetter(message, "Malformed QuotationAccepted event");
            return;
        }
        try {
            processor.process(event);
        } catch (AmqpRejectAndDontRequeueException exception) {
            // Explicitly publish poison/invalid messages to the DLQ, then acknowledge the source message.
            deadLetter(message, exception.getMessage());
        }
        // Other exceptions escape so transient upstream/database failures use listener retry policy.
    }

    private void deadLetter(Message message, String reason) {
        message.getMessageProperties().setHeader("x-fixforward-dead-letter-reason",
                reason == null ? "Rejected QuotationAccepted event" : reason);
        message.getMessageProperties().setDeliveryMode(MessageDeliveryMode.PERSISTENT);
        CorrelationData correlation = new CorrelationData(UUID.randomUUID().toString());
        try {
            rabbitTemplate.send(RabbitMqConfiguration.DEAD_LETTER_EXCHANGE,
                    RabbitMqConfiguration.QUOTATION_ACCEPTED_DLQ_ROUTING_KEY, message, correlation);
            CorrelationData.Confirm confirm = correlation.getFuture().get(5, TimeUnit.SECONDS);
            if (!confirm.isAck() || correlation.getReturned() != null) {
                throw new IllegalStateException("RabbitMQ did not confirm dead-letter publication: "
                        + confirm.getReason());
            }
        } catch (Exception exception) {
            throw new IllegalStateException("Could not publish rejected quotation event to the DLQ", exception);
        }
    }
}
