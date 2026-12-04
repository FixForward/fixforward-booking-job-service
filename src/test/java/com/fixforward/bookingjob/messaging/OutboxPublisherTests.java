package com.fixforward.bookingjob.messaging;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessagePostProcessor;
import org.springframework.amqp.core.ReturnedMessage;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OutboxPublisherTests {

    private final OutboxEventRepository repository = mock(OutboxEventRepository.class);
    private final RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);

    @AfterEach
    void clearInterruptFlag() {
        Thread.interrupted();
    }

    @Test
    void marksEventPublishedOnlyAfterPositiveBrokerConfirmAndVerifiesPersistentJsonMessage()
            throws Exception {
        OutboxEvent event = pendingEvent();
        when(repository.findTop100ByPublishedAtIsNullOrderByOccurredAtAscEventIdAsc())
                .thenReturn(List.of(event));
        completeConfirm(true, null);

        publisher(1_000).publishPendingEvents();

        assertThat(event.getPublishedAt()).isNotNull();
        assertThat(event.getPublishAttempts()).isZero();
        assertThat(event.getLastError()).isNull();

        var processorCaptor = org.mockito.ArgumentCaptor.forClass(MessagePostProcessor.class);
        var correlationCaptor = org.mockito.ArgumentCaptor.forClass(CorrelationData.class);
        verify(rabbitTemplate).convertAndSend(
                eq(RabbitMqConfiguration.EVENTS_EXCHANGE),
                eq(event.getRoutingKey()),
                eq(event.getPayload()),
                processorCaptor.capture(),
                correlationCaptor.capture()
        );

        Message message = processorCaptor.getValue()
                .postProcessMessage(new Message(event.getPayload().getBytes(StandardCharsets.UTF_8)));
        assertThat(message.getMessageProperties().getContentType()).isEqualTo("application/json");
        assertThat(message.getMessageProperties().getMessageId()).isEqualTo(event.getEventId().toString());
        assertThat(message.getMessageProperties().getDeliveryMode())
                .isEqualTo(MessageDeliveryMode.PERSISTENT);
        assertThat(correlationCaptor.getValue().getId()).isEqualTo(event.getEventId().toString());
    }

    @Test
    void leavesEventPendingAndRecordsFailureAfterNegativeBrokerConfirm() {
        OutboxEvent event = pendingEvent();
        when(repository.findTop100ByPublishedAtIsNullOrderByOccurredAtAscEventIdAsc())
                .thenReturn(List.of(event));
        completeConfirm(false, "broker rejected publication");

        publisher(1_000).publishPendingEvents();

        assertThat(event.getPublishedAt()).isNull();
        assertThat(event.getPublishAttempts()).isEqualTo(1);
        assertThat(event.getLastError()).contains("broker rejected publication");
    }

    @Test
    void leavesEventPendingWhenRabbitMqReturnsAnUnroutableMessage() {
        OutboxEvent event = pendingEvent();
        when(repository.findTop100ByPublishedAtIsNullOrderByOccurredAtAscEventIdAsc())
                .thenReturn(List.of(event));
        doAnswer(invocation -> {
            CorrelationData correlationData = invocation.getArgument(4);
            correlationData.setReturned(new ReturnedMessage(
                    new Message(event.getPayload().getBytes(StandardCharsets.UTF_8)),
                    312,
                    "NO_ROUTE",
                    RabbitMqConfiguration.EVENTS_EXCHANGE,
                    event.getRoutingKey()
            ));
            correlationData.getFuture().complete(new CorrelationData.Confirm(true, null));
            return null;
        }).when(rabbitTemplate).convertAndSend(
                anyString(), anyString(), any(), any(MessagePostProcessor.class), any(CorrelationData.class)
        );

        publisher(1_000).publishPendingEvents();

        assertThat(event.getPublishedAt()).isNull();
        assertThat(event.getPublishAttempts()).isEqualTo(1);
        assertThat(event.getLastError()).contains("unroutable");
    }

    @Test
    void leavesEventPendingAndRecordsFailureWhenPublisherConfirmTimesOut() {
        OutboxEvent event = pendingEvent();
        when(repository.findTop100ByPublishedAtIsNullOrderByOccurredAtAscEventIdAsc())
                .thenReturn(List.of(event));

        publisher(1).publishPendingEvents();

        assertThat(event.getPublishedAt()).isNull();
        assertThat(event.getPublishAttempts()).isEqualTo(1);
        assertThat(event.getLastError()).contains("TimeoutException");
    }

    @Test
    void retriesPendingEventOnNextPollAndMarksItPublishedAfterLaterPositiveConfirm() {
        OutboxEvent event = pendingEvent();
        when(repository.findTop100ByPublishedAtIsNullOrderByOccurredAtAscEventIdAsc())
                .thenReturn(List.of(event));
        AtomicInteger sendCount = new AtomicInteger();
        doAnswer(invocation -> {
            CorrelationData correlationData = invocation.getArgument(4);
            boolean ack = sendCount.incrementAndGet() == 2;
            correlationData.getFuture().complete(new CorrelationData.Confirm(ack, "temporary broker rejection"));
            return null;
        }).when(rabbitTemplate).convertAndSend(
                anyString(), anyString(), any(), any(MessagePostProcessor.class), any(CorrelationData.class)
        );

        OutboxPublisher publisher = publisher(1_000);
        publisher.publishPendingEvents();

        assertThat(event.getPublishedAt()).isNull();
        assertThat(event.getPublishAttempts()).isEqualTo(1);

        publisher.publishPendingEvents();

        assertThat(event.getPublishedAt()).isNotNull();
        assertThat(event.getPublishAttempts()).isEqualTo(1);
        verify(rabbitTemplate, org.mockito.Mockito.times(2)).convertAndSend(
                anyString(), anyString(), any(), any(MessagePostProcessor.class), any(CorrelationData.class)
        );
    }

    @Test
    void leavesEventPendingWhenRabbitTemplateThrowsBeforeConfirm() {
        OutboxEvent event = pendingEvent();
        when(repository.findTop100ByPublishedAtIsNullOrderByOccurredAtAscEventIdAsc())
                .thenReturn(List.of(event));
        doThrow(new IllegalStateException("RabbitMQ connection unavailable"))
                .when(rabbitTemplate).convertAndSend(
                        anyString(), anyString(), any(), any(MessagePostProcessor.class), any(CorrelationData.class)
                );

        publisher(1_000).publishPendingEvents();

        assertThat(event.getPublishedAt()).isNull();
        assertThat(event.getPublishAttempts()).isEqualTo(1);
        assertThat(event.getLastError()).contains("RabbitMQ connection unavailable");
    }

    @Test
    void restoresInterruptFlagAndLeavesEventPendingWhenConfirmWaitIsInterrupted() {
        OutboxEvent event = pendingEvent();
        when(repository.findTop100ByPublishedAtIsNullOrderByOccurredAtAscEventIdAsc())
                .thenReturn(List.of(event));

        Thread.currentThread().interrupt();
        publisher(1_000).publishPendingEvents();

        assertThat(Thread.currentThread().isInterrupted()).isTrue();
        assertThat(event.getPublishedAt()).isNull();
        assertThat(event.getPublishAttempts()).isEqualTo(1);
        assertThat(event.getLastError()).contains("Interrupted");
    }

    @Test
    void continuesProcessingLaterEventsWhenAnEarlierEventFails() {
        OutboxEvent failedEvent = pendingEvent();
        OutboxEvent successfulEvent = pendingEvent();
        when(repository.findTop100ByPublishedAtIsNullOrderByOccurredAtAscEventIdAsc())
                .thenReturn(List.of(failedEvent, successfulEvent));
        AtomicInteger sendCount = new AtomicInteger();
        doAnswer(invocation -> {
            CorrelationData correlationData = invocation.getArgument(4);
            boolean ack = sendCount.incrementAndGet() == 2;
            correlationData.getFuture().complete(new CorrelationData.Confirm(ack, "first event rejected"));
            return null;
        }).when(rabbitTemplate).convertAndSend(
                anyString(), anyString(), any(), any(MessagePostProcessor.class), any(CorrelationData.class)
        );

        publisher(1_000).publishPendingEvents();

        assertThat(failedEvent.getPublishedAt()).isNull();
        assertThat(failedEvent.getPublishAttempts()).isEqualTo(1);
        assertThat(successfulEvent.getPublishedAt()).isNotNull();
        assertThat(successfulEvent.getPublishAttempts()).isZero();
    }

    @Test
    void configuresDurableTopicExchange() {
        var exchange = new RabbitMqConfiguration().fixforwardEventsExchange();

        assertThat(exchange.getName()).isEqualTo("fixforward.events");
        assertThat(exchange.getType()).isEqualTo("topic");
        assertThat(exchange.isDurable()).isTrue();
        assertThat(exchange.isAutoDelete()).isFalse();
    }

    private OutboxPublisher publisher(long timeoutMs) {
        return new OutboxPublisher(repository, rabbitTemplate, timeoutMs);
    }

    private OutboxEvent pendingEvent() {
        UUID eventId = UUID.randomUUID();
        return OutboxEvent.create(
                eventId,
                RepairJobStatusChangedEvent.EVENT_TYPE,
                RepairJobStatusChangedEvent.SCHEMA_VERSION,
                "RepairJob",
                UUID.randomUUID(),
                RepairJobStatusChangedEvent.ROUTING_KEY,
                "{\"eventId\":\"" + eventId + "\"}",
                Instant.now()
        );
    }

    private void completeConfirm(boolean ack, String reason) {
        doAnswer(invocation -> {
            CorrelationData correlationData = invocation.getArgument(4);
            correlationData.getFuture().complete(new CorrelationData.Confirm(ack, reason));
            return null;
        }).when(rabbitTemplate).convertAndSend(
                anyString(), anyString(), any(), any(MessagePostProcessor.class), any(CorrelationData.class)
        );
    }
}
