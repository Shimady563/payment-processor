package com.shimady.kafka.common.idempotency;

public final class NoOpIdempotencyStrategy implements IdempotencyStrategy {

    @Override
    public boolean markProcessed(IdempotencyContext context) {
        return false;
    }
}
