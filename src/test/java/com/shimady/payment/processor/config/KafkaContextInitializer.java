package com.shimady.payment.processor.config;

import com.shimady.payment.processor.config.containers.PaymentKafkaContainer;
import org.springframework.boot.test.util.TestPropertyValues;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;

public class KafkaContextInitializer implements ApplicationContextInitializer<ConfigurableApplicationContext> {

    @Override
    public void initialize(ConfigurableApplicationContext applicationContext) {
        var container = PaymentKafkaContainer.getInstance();
        TestPropertyValues.of(
                "task.kafka.bootstrapServers=" + container.getBootstrapServers()
        ).applyTo(applicationContext.getEnvironment());
    }
}
