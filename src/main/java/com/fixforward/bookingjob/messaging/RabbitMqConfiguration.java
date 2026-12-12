package com.fixforward.bookingjob.messaging;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.beans.factory.annotation.Qualifier;

@Configuration(proxyBeanMethods = false)
public class RabbitMqConfiguration {
    public static final String EVENTS_EXCHANGE = "fixforward.events";
    public static final String QUOTATION_ACCEPTED_QUEUE = "booking.quotation-accepted.v1";
    public static final String DEAD_LETTER_EXCHANGE = "fixforward.events.dlx";
    public static final String QUOTATION_ACCEPTED_DLQ = "booking.quotation-accepted.v1.dlq";
    public static final String QUOTATION_ACCEPTED_ROUTING_KEY = "quotation.accepted.v1";
    public static final String QUOTATION_ACCEPTED_DLQ_ROUTING_KEY = "quotation.accepted.v1.dead";
    public static final String REPAIR_COMPLETION_QUEUE = "booking.repair-completion.v1";
    public static final String REPAIR_COMPLETION_DLQ = "booking.repair-completion.v1.dlq";
    public static final String REPAIR_COMPLETION_ROUTING_KEY = "repair-job.completion.v1";
    public static final String REPAIR_COMPLETION_DLQ_ROUTING_KEY = "repair-job.completion.v1.dead";

    @Bean
    public TopicExchange fixforwardEventsExchange() { return new TopicExchange(EVENTS_EXCHANGE, true, false); }
    @Bean
    public DirectExchange fixforwardEventsDeadLetterExchange() { return new DirectExchange(DEAD_LETTER_EXCHANGE, true, false); }

    @Bean
    public Queue quotationAcceptedQueue() {
        return QueueBuilder.durable(QUOTATION_ACCEPTED_QUEUE)
                .deadLetterExchange(DEAD_LETTER_EXCHANGE).deadLetterRoutingKey(QUOTATION_ACCEPTED_DLQ_ROUTING_KEY).build();
    }
    @Bean
    public Binding quotationAcceptedBinding(@Qualifier("quotationAcceptedQueue") Queue queue,
            @Qualifier("fixforwardEventsExchange") TopicExchange exchange) {
        return BindingBuilder.bind(queue).to(exchange).with(QUOTATION_ACCEPTED_ROUTING_KEY);
    }
    @Bean
    public Queue quotationAcceptedDeadLetterQueue() { return QueueBuilder.durable(QUOTATION_ACCEPTED_DLQ).build(); }
    @Bean
    public Binding quotationAcceptedDeadLetterBinding(
            @Qualifier("quotationAcceptedDeadLetterQueue") Queue queue,
            @Qualifier("fixforwardEventsDeadLetterExchange") DirectExchange exchange) {
        return BindingBuilder.bind(queue).to(exchange).with(QUOTATION_ACCEPTED_DLQ_ROUTING_KEY);
    }

    @Bean
    public Queue repairCompletionQueue() {
        return QueueBuilder.durable(REPAIR_COMPLETION_QUEUE)
                .deadLetterExchange(DEAD_LETTER_EXCHANGE).deadLetterRoutingKey(REPAIR_COMPLETION_DLQ_ROUTING_KEY).build();
    }
    @Bean
    public Binding repairCompletionBinding(@Qualifier("repairCompletionQueue") Queue queue,
            @Qualifier("fixforwardEventsExchange") TopicExchange exchange) {
        return BindingBuilder.bind(queue).to(exchange).with(REPAIR_COMPLETION_ROUTING_KEY);
    }
    @Bean
    public Queue repairCompletionDeadLetterQueue() { return QueueBuilder.durable(REPAIR_COMPLETION_DLQ).build(); }
    @Bean
    public Binding repairCompletionDeadLetterBinding(
            @Qualifier("repairCompletionDeadLetterQueue") Queue queue,
            @Qualifier("fixforwardEventsDeadLetterExchange") DirectExchange exchange) {
        return BindingBuilder.bind(queue).to(exchange).with(REPAIR_COMPLETION_DLQ_ROUTING_KEY);
    }
}
