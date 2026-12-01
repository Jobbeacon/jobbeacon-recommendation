package com.jobbeacon.recommendation.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * Publishes to the shared topic exchange without an outbox, like the backend does: waits for the broker's confirm and
 * retries a few times; an event that still fails is logged and dropped.
 */
@Slf4j
@Component
public class RabbitEventPublisher implements EventPublisher {

    static final String PRODUCER = "jobbeacon-recommendation";
    private static final int MAX_ATTEMPTS = 3;
    private static final Duration CONFIRM_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration RETRY_DELAY = Duration.ofMillis(500);

    private final RabbitTemplate rabbitTemplate;
    // Spring's ObjectMapper (global snake_case, ISO instants), which is what the consumers expect.
    private final ObjectMapper objectMapper;
    private final String exchange;

    public RabbitEventPublisher(RabbitTemplate rabbitTemplate, ObjectMapper objectMapper, EventsProperties properties) {
        this.rabbitTemplate = rabbitTemplate;
        this.objectMapper = objectMapper;
        this.exchange = properties.exchange();
    }

    @Override
    public boolean publish(String routingKey, String eventType, UUID userId, Object payload) {
        EventEnvelope<Object> envelope =
            new EventEnvelope<>(UUID.randomUUID(), eventType, Instant.now(), PRODUCER, userId, payload);
        Message message;
        try {
            message = MessageBuilder.withBody(objectMapper.writeValueAsBytes(envelope))
                .setContentType(MediaType.APPLICATION_JSON_VALUE)
                .setDeliveryMode(MessageDeliveryMode.PERSISTENT)
                .setMessageId(envelope.eventId().toString())
                .build();
        } catch (JsonProcessingException e) {
            log.error("Cannot serialize {} for user {}: {}", eventType, userId, e.getMessage());
            return false;
        }

        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                rabbitTemplate.invoke(operations -> {
                    operations.send(exchange, routingKey, message);
                    operations.waitForConfirmsOrDie(CONFIRM_TIMEOUT.toMillis());
                    return null;
                });
                return true;
            } catch (AmqpException e) {
                log.warn("Publishing {} for user {} failed (attempt {}/{}): {}", eventType, userId, attempt,
                    MAX_ATTEMPTS, e.getMessage());
                if (attempt < MAX_ATTEMPTS && !sleep()) {
                    break;
                }
            }
        }
        log.error("Giving up on {} {} for user {}", eventType, envelope.eventId(), userId);
        return false;
    }

    private static boolean sleep() {
        try {
            Thread.sleep(RETRY_DELAY.toMillis());
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
}
