package com.shimady.kafka.common.idempotency;

public interface IdempotencyStrategy {

    boolean markProcessed(IdempotencyContext context);
}
