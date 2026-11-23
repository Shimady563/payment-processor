package com.shimady.kafka.common.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.util.LinkedHashMap;
import java.util.Map;

@Getter
@Setter
public class ProducerProperties {

    @NotBlank
    private String topic;

    @NotBlank
    private String clientId;

    @NotBlank
    private String acks = "all";

    @NotNull
    private Map<String, String> properties = new LinkedHashMap<>();
}
