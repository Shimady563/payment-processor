package com.shimady.kafka.common.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import org.springframework.validation.annotation.Validated;

import java.util.LinkedHashMap;
import java.util.Map;

@Getter
@Setter
@Validated
public class ProducerProperties {

    private String topic;

    @NotBlank
    private String clientId;

    @NotBlank
    private String acks = "all";

    @NotNull
    private Integer retries = Integer.MAX_VALUE;

    @NotNull
    private Boolean enableIdempotence = true;

    @NotNull
    private Map<String, String> additionalProps = new LinkedHashMap<>();
}
