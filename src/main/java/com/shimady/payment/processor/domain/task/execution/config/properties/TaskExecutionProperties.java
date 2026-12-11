package com.shimady.payment.processor.domain.task.execution.config.properties;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Getter
@Setter
@Validated
@ConfigurationProperties("task.execution")
public class TaskExecutionProperties {

    @Positive
    private Integer attemptDelayMs;

    @Positive
    private Integer maxRetryAttempts;

    @Positive
    private Integer leaseForSec;

    @Positive
    private Integer workerPoolSize;

    @Positive
    private Integer waitForShutdownMs;

    @Valid
    private Timeout timeout;

    @Getter
    @Setter
    public static class Timeout {

        @Positive
        private Integer batchSize;
    }
}
