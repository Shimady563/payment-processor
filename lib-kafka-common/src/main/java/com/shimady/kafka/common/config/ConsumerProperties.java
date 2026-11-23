package com.shimady.kafka.common.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import org.springframework.validation.annotation.Validated;

import java.util.LinkedHashMap;
import java.util.Map;

@Setter
@Getter
@Validated
public class ConsumerProperties {

    @NotBlank
    private String topic;

    @NotBlank
    private String groupId;

    @NotNull
    private Integer concurrency = 1;

    @NotBlank
    private String autoOffsetReset = "earliest";

    @NotNull
    private Integer maxPollRecords = 500;

    @NotNull
    private Integer maxRetryAttempts = 1;

    @Valid
    private ConsumerProperties.DeadLetterTopic dlt = new DeadLetterTopic();

    @NotNull
    private Map<String, String> additionalProps = new LinkedHashMap<>();

    @Setter
    @Getter
    public static class DeadLetterTopic {

        private String name;
    }
}