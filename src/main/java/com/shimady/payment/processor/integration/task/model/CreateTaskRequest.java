package com.shimady.payment.processor.integration.task.model;

import java.time.Duration;
import java.util.UUID;

public record CreateTaskRequest(
        UUID messageId,
        String name,
        Duration workloadTime
) {
}
