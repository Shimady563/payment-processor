package com.shimady.kafka.common.idempotency;

public record IdempotencyContext(
        String listenerName,
        String topic,
        String key
) {
}
