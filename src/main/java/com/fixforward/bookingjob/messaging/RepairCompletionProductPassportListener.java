package com.fixforward.bookingjob.messaging;

import com.fixforward.bookingjob.messaging.RepairCompletionEvent;
import java.util.Map;
import java.util.UUID;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.ObjectMapper;

/** Resolves the canonical Repair Request product mapping and writes an idempotent Product Passport history item. */
@Component
@ConditionalOnProperty(name = "fixforward.messaging.product-passport-consumer-enabled", havingValue = "true", matchIfMissing = true)
public class RepairCompletionProductPassportListener {
    private final ObjectMapper mapper;
    private final BookingInternalTokenProvider tokens;
    private final RestClient repairRequests;
    private final RestClient products;

    @Autowired
    public RepairCompletionProductPassportListener(ObjectMapper mapper, BookingInternalTokenProvider tokens,
            @Value("${booking.repair-request-service.base-url}") String repairRequestUrl,
            @Value("${booking.product-service.base-url}") String productUrl) {
        this.mapper = mapper;
        this.tokens = tokens;
        this.repairRequests = RestClient.builder().baseUrl(repairRequestUrl).build();
        this.products = RestClient.builder().baseUrl(productUrl).build();
    }

    RepairCompletionProductPassportListener(ObjectMapper mapper, BookingInternalTokenProvider tokens,
            RestClient repairRequests, RestClient products) {
        this.mapper = mapper;
        this.tokens = tokens;
        this.repairRequests = repairRequests;
        this.products = products;
    }

    @RabbitListener(queues = RabbitMqConfiguration.REPAIR_COMPLETION_QUEUE)
    public void consume(Message message) {
        final RepairCompletionEvent event;
        try {
            event = mapper.readValue(message.getBody(), RepairCompletionEvent.class);
        } catch (Exception exception) {
            throw new AmqpRejectAndDontRequeueException("Malformed RepairCompletion.v1 event", exception);
        }
        if (event.eventId() == null || event.repairRequestId() == null || event.customerId() == null
                || event.repairJobId() == null || event.schemaVersion() != RepairCompletionEvent.SCHEMA_VERSION
                || !(RepairCompletionEvent.REPORT_SUBMITTED.equals(event.eventType())
                    || RepairCompletionEvent.CUSTOMER_CONFIRMED.equals(event.eventType()))) {
            throw new AmqpRejectAndDontRequeueException("Invalid RepairCompletion.v1 event");
        }

        @SuppressWarnings("unchecked")
        Map<String, Object> mapping = repairRequests.get()
                .uri("/internal/v1/repair-requests/{id}/product-reference", event.repairRequestId())
                .headers(h -> h.setBearerAuth(tokens.token("booking.product.read")))
                .retrieve().body(Map.class);
        if (mapping == null || !event.repairRequestId().toString().equals(mapping.get("repairRequestId"))
                || !event.customerId().toString().equals(mapping.get("customerId"))
                || !(mapping.get("productId") instanceof String productIdValue)) {
            throw new IllegalStateException("Repair Request Service returned an invalid product ownership mapping");
        }
        UUID productId = UUID.fromString(productIdValue);
        String historyType = RepairCompletionEvent.CUSTOMER_CONFIRMED.equals(event.eventType())
                ? "REPAIR_CUSTOMER_CONFIRMED" : "REPAIR_COMPLETION";
        String description = event.workPerformed() == null ? event.eventType() : event.workPerformed();
        ProductHistoryWriteRequest request = new ProductHistoryWriteRequest(event.customerId(), historyType,
                event.repairJobId(), "booking-job-service", description);
        products.post().uri("/internal/v1/products/{id}/history", productId)
                .contentType(MediaType.APPLICATION_JSON)
                .headers(h -> h.setBearerAuth(tokens.token("product.history.write")))
                .body(request).retrieve().toBodilessEntity();
    }

    private record ProductHistoryWriteRequest(UUID customerId, String historyType, UUID referenceId,
            String sourceService, String description) { }
}
