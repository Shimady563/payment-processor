package com.shimady.payment.processor.domain.task.controller.dto;

import com.shimady.payment.processor.domain.task.model.TaskStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Duration;
import java.time.ZonedDateTime;
import java.util.UUID;

@Schema(description = "Task information")
public record TaskDto(

        @Schema(description = "Task identifier", example = "1",
                requiredMode = Schema.RequiredMode.REQUIRED)
        Long id,

        @Schema(description = "Message identifier", example = "e7677d49-1d1c-4a9f-a0f5-bc8d2776c25f",
                requiredMode = Schema.RequiredMode.REQUIRED)
        UUID messageId,

        @Schema(description = "Task name", example = "Create payment",
                requiredMode = Schema.RequiredMode.REQUIRED)
        String name,

        @Schema(description = "Task status", example = "NEW",
                requiredMode = Schema.RequiredMode.REQUIRED)
        TaskStatus status,

        @Schema(description = "Workload duration", example = "PT5M",
                requiredMode = Schema.RequiredMode.REQUIRED)
        Duration workloadTime,

        @Schema(description = "Task creation timestamp", example = "2026-12-08T10:00:00Z",
                requiredMode = Schema.RequiredMode.REQUIRED)
        ZonedDateTime createdAt,

        @Schema(description = "Next scheduled attempt timestamp", example = "2026-12-08T10:00:05Z",
                requiredMode = Schema.RequiredMode.REQUIRED)
        ZonedDateTime nextAttemptAt,

        @Schema(description = "Task start timestamp", example = "2026-12-08T10:00:01Z")
        ZonedDateTime startedAt,

        @Schema(description = "Task finish timestamp", example = "2026-12-08T10:05:00Z")
        ZonedDateTime finishedAt,

        @Schema(description = "Current attempt number", example = "0")
        Integer attempt,

        @Schema(description = "Current progress percentage", example = "0")
        Integer progress,

        @Schema(description = "Result description if task has a result", example = "Success")
        String resultDescription
) {
}
