package com.fixforward.bookingjob.messaging;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withCreatedEntity;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

class RepairCompletionProductPassportListenerTests {
    @Test
    void resolvesAuthoritativeProductMappingAndWritesCompletionHistory() {
        UUID eventId = UUID.randomUUID();
        UUID repairJobId = UUID.randomUUID();
        UUID repairRequestId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        BookingInternalTokenProvider tokens = mock(BookingInternalTokenProvider.class);
        when(tokens.token("booking.product.read")).thenReturn("mapping-token");
        when(tokens.token("product.history.write")).thenReturn("write-token");

        RestClient.Builder repairBuilder = RestClient.builder().baseUrl("http://repair-request");
        MockRestServiceServer repairServer = MockRestServiceServer.bindTo(repairBuilder).build();
        RestClient.Builder productBuilder = RestClient.builder().baseUrl("http://product");
        MockRestServiceServer productServer = MockRestServiceServer.bindTo(productBuilder).build();

        repairServer.expect(requestTo("http://repair-request/internal/v1/repair-requests/" + repairRequestId + "/product-reference"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("Authorization", "Bearer mapping-token"))
                .andRespond(withSuccess("""
                    {"repairRequestId":"%s","customerId":"%s","productId":"%s"}
                    """.formatted(repairRequestId, customerId, productId), MediaType.APPLICATION_JSON));
        productServer.expect(requestTo("http://product/internal/v1/products/" + productId + "/history"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer write-token"))
                .andExpect(content().json("""
                    {"customerId":"%s","historyType":"REPAIR_COMPLETION","referenceId":"%s",
                     "sourceService":"booking-job-service","description":"Replaced the pump"}
                    """.formatted(customerId, repairJobId)))
                .andRespond(withCreatedEntity(java.net.URI.create("http://product/history/1")));

        var listener = new RepairCompletionProductPassportListener(JsonMapper.builder().build(), tokens,
                repairBuilder.build(), productBuilder.build());
        String payload = """
            {"eventId":"%s","eventType":"RepairCompletionReportSubmitted","schemaVersion":1,
             "occurredAt":"%s","repairJobId":"%s","bookingId":"%s","repairRequestId":"%s",
             "customerId":"%s","providerId":null,"technicianId":null,"workPerformed":"Replaced the pump",
             "partsUsed":[],"repairCost":125.00,"currency":"INR","warrantyApplicable":false,
             "warrantyMonths":null,"warrantyTerms":null,"customerConfirmed":false}
            """.formatted(eventId, Instant.parse("2026-12-12T10:00:00Z"), repairJobId,
                UUID.randomUUID(), repairRequestId, customerId);
        listener.consume(new Message(payload.getBytes(StandardCharsets.UTF_8), new MessageProperties()));

        repairServer.verify();
        productServer.verify();
    }

    @Test
    void refusesProductWriteWhenRepairRequestOwnershipMappingDoesNotMatchEvent() {
        UUID repairJobId = UUID.randomUUID();
        UUID repairRequestId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        BookingInternalTokenProvider tokens = mock(BookingInternalTokenProvider.class);
        when(tokens.token("booking.product.read")).thenReturn("mapping-token");
        RestClient.Builder repairBuilder = RestClient.builder().baseUrl("http://repair-request");
        MockRestServiceServer repairServer = MockRestServiceServer.bindTo(repairBuilder).build();
        RestClient.Builder productBuilder = RestClient.builder().baseUrl("http://product");
        MockRestServiceServer productServer = MockRestServiceServer.bindTo(productBuilder).build();
        repairServer.expect(requestTo("http://repair-request/internal/v1/repair-requests/" + repairRequestId + "/product-reference"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                    {"repairRequestId":"%s","customerId":"%s","productId":"%s"}
                    """.formatted(repairRequestId, UUID.randomUUID(), UUID.randomUUID()), MediaType.APPLICATION_JSON));
        var listener = new RepairCompletionProductPassportListener(JsonMapper.builder().build(), tokens,
                repairBuilder.build(), productBuilder.build());
        String payload = """
            {"eventId":"%s","eventType":"RepairCompletionReportSubmitted","schemaVersion":1,
             "occurredAt":"%s","repairJobId":"%s","bookingId":"%s","repairRequestId":"%s",
             "customerId":"%s","providerId":null,"technicianId":null,"workPerformed":"Work done",
             "partsUsed":[],"repairCost":100.00,"currency":"INR","warrantyApplicable":false,
             "warrantyMonths":null,"warrantyTerms":null,"customerConfirmed":false}
            """.formatted(UUID.randomUUID(), Instant.parse("2026-12-12T10:00:00Z"), repairJobId,
                UUID.randomUUID(), repairRequestId, customerId);
        assertThatThrownBy(() -> listener.consume(
                new Message(payload.getBytes(StandardCharsets.UTF_8), new MessageProperties())))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("invalid product ownership mapping");
        repairServer.verify();
        productServer.verify();
    }
}
