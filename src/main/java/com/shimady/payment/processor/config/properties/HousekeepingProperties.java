package com.shimady.payment.processor.config.properties;

import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Getter
@Setter
@Validated
@ConfigurationProperties("housekeeping")
public class HousekeepingProperties {

    @Positive
    private Integer keepTaskDays;
}
