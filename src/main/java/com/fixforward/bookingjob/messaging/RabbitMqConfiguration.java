package com.fixforward.bookingjob.messaging;

import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class RabbitMqConfiguration {

    public static final String EVENTS_EXCHANGE = "fixforward.events";

    @Bean
    public TopicExchange fixforwardEventsExchange() {
        return new TopicExchange(EVENTS_EXCHANGE, true, false);
    }
}
