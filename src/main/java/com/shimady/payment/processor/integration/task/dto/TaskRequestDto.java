package com.shimady.payment.processor.integration.task.dto;

import com.shimady.kafka.common.consumer.InputMessage;
import com.shimady.payment.processor.integration.common.validation.PositiveDuration;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.NonNull;

import java.time.Duration;
import java.util.UUID;

@Schema(description = "Task request message")
public record TaskRequestDto(
        @NotNull(message = "Id cannot be null")
        @Schema(description = "Task identifier", example = "e7677d49-1d1c-4a9f-a0f5-bc8d2776c25f")
        UUID messageId,

        @Size(max = 255, message = "Name should have size less than or equal to 255 characters")
        @NotBlank(message = "Name cannot be blank")
        @Schema(description = "Task name", example = "Create payment")
        String name,

        @NotNull(message = "Workload time cannot be null")
        @PositiveDuration(message = "Workload time cannot be negative")
        @Schema(description = "Workload", example = "Duration of task processing")
        Duration workloadTime
) implements InputMessage {

    @Override
    public @NonNull String getMessageId() {
        return messageId.toString();
    }
}
