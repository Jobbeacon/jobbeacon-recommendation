package com.jobbeacon.recommendation.messaging;

import java.time.Instant;
import java.util.UUID;

/**
 * Common wrapper of every event on the {@code jobbeacon.events} exchange (same contract as Jobbeacon-notification's
 * EventEnvelope). {@code eventId} is generated per event and is the consumer's idempotency key; {@code userId} is the
 * backend user id.
 */
public record EventEnvelope<T>(
    UUID eventId,
    String eventType,
    Instant occurredAt,
    String producer,
    UUID userId,
    T payload
) {
}
