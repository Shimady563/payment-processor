package com.shimady.payment.processor.config;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.utility.DockerImageName;

@Testcontainers
public interface KafkaConfiguration {

    @Container
    KafkaContainer KAFKA = new KafkaContainer(DockerImageName.parse("apache/kafka-native:4.4.0"));

    @DynamicPropertySource
    static void dynamicPropertyRegistration(DynamicPropertyRegistry registry) {
        registry.add("task.kafka.bootstrapServers", KAFKA::getBootstrapServers);
    }
}
