package com.shimady.kafka.common.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.util.LinkedHashMap;
import java.util.Map;

@Setter
@Getter
public class ConsumerProperties {

    @NotBlank
    private String topic;

    @NotBlank
    private String groupId;

    @NotNull
    private Integer concurrency = 1;

    @NotBlank
    private String autoOffsetReset = "latest";

    @NotNull
    private Integer maxPollRecords = 500;

    @Valid
    private ConsumerProperties.DeadLetterTopic dlt;

    @NotNull
    private Map<String, String> properties = new LinkedHashMap<>();

    @Setter
    @Getter
    public static class DeadLetterTopic {

        @NotBlank
        private String name;
    }
}