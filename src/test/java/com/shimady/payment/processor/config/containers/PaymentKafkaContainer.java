package com.shimady.payment.processor.config.containers;

import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.utility.DockerImageName;

import java.time.Duration;

public class PaymentKafkaContainer extends KafkaContainer {
    private static final String IMAGE = "apache/kafka-native:4.4.0";
    private static final PaymentKafkaContainer CONTAINER = new PaymentKafkaContainer();

    private PaymentKafkaContainer() {
        super(DockerImageName.parse(IMAGE));
        withStartupTimeout(Duration.ofMinutes(3));
    }

    public static PaymentKafkaContainer getInstance() {
        if (!CONTAINER.isRunning()) {
            CONTAINER.start();
        }
        return CONTAINER;
    }
}
