package com.shimady.kafka.common.idempotency;

public final class NoOpIdempotencyStrategy implements IdempotencyStrategy {

    @Override
    public boolean isProcessed(IdempotencyContext context) {
        return false;
    }

    @Override
    public void markProcessed(IdempotencyContext context) {
    }
}
