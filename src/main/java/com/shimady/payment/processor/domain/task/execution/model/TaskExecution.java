package com.shimady.payment.processor.domain.task.execution.model;

import java.time.Duration;
import java.time.ZonedDateTime;
import java.util.UUID;

public record TaskExecution(
        UUID id,
        Long taskId,
        UUID messageId,
        Duration workloadTime,
        ZonedDateTime leaseUntil
) {
}
