package com.jobbeacon.recommendation.messaging;

import java.util.UUID;

/** Publishes integration events for other services. */
public interface EventPublisher {

    /** @return true when the broker accepted the event; false when it was given up on (already logged) */
    boolean publish(String routingKey, String eventType, UUID userId, Object payload);
}
