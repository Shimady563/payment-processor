package com.shimady.payment.processor.integration.task.config.properties;

import com.shimady.kafka.common.config.ConsumerProperties;
import com.shimady.kafka.common.config.ProducerProperties;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Getter
@Setter
@Validated
@ConfigurationProperties("task.kafka")
public class TaskIntegrationProperties {

    @NotNull
    private Boolean enabled;

    @NotBlank
    private String bootstrapServers;

    @Valid
    private ProducerProperties producer;

    @Valid
    private ConsumerProperties consumer;
}
