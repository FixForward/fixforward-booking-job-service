package com.fixforward.bookingjob.messaging;

import com.fixforward.bookingjob.quotation.QuotationAcceptedEvent;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
@ConditionalOnProperty(name = "fixforward.messaging.quotation-consumer-enabled", havingValue = "true", matchIfMissing = true)
public class QuotationAcceptedEventListener {
    public static final String QUEUE = "booking.quotation-accepted.v1";
    private final ObjectMapper objectMapper;
    private final QuotationAcceptedEventProcessor processor;

    public QuotationAcceptedEventListener(ObjectMapper objectMapper, QuotationAcceptedEventProcessor processor) {
        this.objectMapper = objectMapper;
        this.processor = processor;
    }

    @RabbitListener(queues = QUEUE)
    public void onMessage(Message message) {
        final QuotationAcceptedEvent event;
        try {
            event = objectMapper.readValue(message.getBody(), QuotationAcceptedEvent.class);
        } catch (Exception exception) {
            throw new AmqpRejectAndDontRequeueException("Malformed QuotationAccepted event", exception);
        }
        // Processing exceptions intentionally escape so transient failures use listener retry policy.
        processor.process(event);
    }
}
