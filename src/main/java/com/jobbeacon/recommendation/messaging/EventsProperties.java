package com.jobbeacon.recommendation.messaging;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** @param exchange the shared durable topic exchange every service publishes integration events to */
@ConfigurationProperties(prefix = "app.rabbitmq.events")
public record EventsProperties(String exchange) {
}
