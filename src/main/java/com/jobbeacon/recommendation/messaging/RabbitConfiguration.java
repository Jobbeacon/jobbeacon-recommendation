package com.jobbeacon.recommendation.messaging;

import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Declares the shared exchange (with the same arguments as its consumers do, so the declarations agree) so that
 * publishing works even before Jobbeacon-notification has started. Queues and bindings belong to the consumers.
 */
@Configuration
public class RabbitConfiguration {

    @Bean
    public TopicExchange eventsExchange(EventsProperties properties) {
        return new TopicExchange(properties.exchange(), true, false);
    }
}
