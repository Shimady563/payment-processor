package com.shimady.kafka.common.idempotency;

public interface IdempotencyStrategy {

    boolean isProcessed(IdempotencyContext context);

    void markProcessed(IdempotencyContext context);
}
