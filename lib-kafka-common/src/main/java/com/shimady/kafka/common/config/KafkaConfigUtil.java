package com.shimady.kafka.common.config;

import com.shimady.kafka.common.consumer.KafkaMessageListener;
import com.shimady.kafka.common.consumer.LoggingConsumerRecordRecoverer;
import lombok.experimental.UtilityClass;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.TopicPartition;
import org.springframework.kafka.core.*;
import org.springframework.kafka.listener.*;
import org.springframework.kafka.support.ExponentialBackOffWithMaxRetries;
import org.springframework.util.backoff.BackOff;
import tools.jackson.databind.deser.jdk.StringDeserializer;

import java.util.LinkedHashMap;
import java.util.Map;

@UtilityClass
public class KafkaConfigUtil {
    private static final String MAX_RETRY_ATTEMPTS_PROPERTY = "retry.max.attempts";

    public static ProducerFactory<String, String> createProducerFactory(
            String bootstrapServers,
            ProducerProperties producerProperties
    ) {
        Map<String, Object> config = buildProducerConfig(bootstrapServers, producerProperties);
        return new DefaultKafkaProducerFactory<>(config);
    }

    public static <T> ConcurrentMessageListenerContainer<String, String> createListenerContainer(
            String bootstrapServers,
            ConsumerProperties properties,
            KafkaMessageListener<T> messageListener
    ) {
        ConsumerFactory<String, String> consumerFactory = new DefaultKafkaConsumerFactory<>(
                buildConsumerConfig(bootstrapServers, properties)
        );
        ContainerProperties containerProperties = new ContainerProperties(properties.getTopic());
        containerProperties.setGroupId(properties.getGroupId());
        containerProperties.setAckMode(ContainerProperties.AckMode.MANUAL);
        ConcurrentMessageListenerContainer<String, String> container = new ConcurrentMessageListenerContainer<>(
                consumerFactory,
                containerProperties
        );
        container.setupMessageListener(messageListener);
        container.setConcurrency(properties.getConcurrency());
        container.setCommonErrorHandler(createErrorHandler(properties, new LoggingConsumerRecordRecoverer()));
        return container;
    }

    public static <T> ConcurrentMessageListenerContainer<String, String> createRecoveringListenerContainer(
            String bootstrapServers,
            ConsumerProperties consumerProperties,
            ProducerProperties producerProperties,
            KafkaMessageListener<T> messageListener
    ) {
        ConsumerFactory<String, String> consumerFactory = new DefaultKafkaConsumerFactory<>(
                buildConsumerConfig(bootstrapServers, consumerProperties)
        );
        ContainerProperties containerProperties = new ContainerProperties(consumerProperties.getTopic());
        containerProperties.setGroupId(consumerProperties.getGroupId());
        containerProperties.setAckMode(ContainerProperties.AckMode.MANUAL);
        ConcurrentMessageListenerContainer<String, String> container = new ConcurrentMessageListenerContainer<>(
                consumerFactory,
                containerProperties
        );
        container.setupMessageListener(messageListener);
        container.setConcurrency(consumerProperties.getConcurrency());
        container.setCommonErrorHandler(
                createErrorHandler(
                        consumerProperties,
                        createRecoverer(
                                bootstrapServers,
                                consumerProperties,
                                producerProperties)
                )
        );
        return container;
    }

    private static CommonErrorHandler createErrorHandler(
            ConsumerProperties consumerProperties,
            ConsumerRecordRecoverer recoverer
    ) {
        int maxRetryAttempts = Integer.parseInt(consumerProperties.getProperties().get(MAX_RETRY_ATTEMPTS_PROPERTY));
        BackOff backOff = new ExponentialBackOffWithMaxRetries(maxRetryAttempts);
        return new DefaultErrorHandler(recoverer, backOff);
    }

    private static ConsumerRecordRecoverer createRecoverer(
            String bootstrapServers,
            ConsumerProperties consumerProperties,
            ProducerProperties producerProperties
    ) {
        return new DeadLetterPublishingRecoverer(
                new KafkaTemplate<>(createProducerFactory(bootstrapServers, producerProperties)),
                ((record, e) ->
                        new TopicPartition(consumerProperties.getDlt().getName(), record.partition()))
        );
    }

    private static Map<String, Object> buildConsumerConfig(String bootstrapServers, ConsumerProperties consumerProperties) {
        Map<String, Object> config = new LinkedHashMap<>(consumerProperties.getProperties());
        config.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        config.put(ConsumerConfig.GROUP_ID_CONFIG, consumerProperties.getGroupId());
        config.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        config.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        config.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, consumerProperties.getAutoOffsetReset());
        config.put(ConsumerConfig.MAX_POLL_RECORDS_CONFIG, consumerProperties.getMaxPollRecords());
        return config;
    }

    private static Map<String, Object> buildProducerConfig(String bootstrapServers, ProducerProperties producerProperties) {
        Map<String, Object> config = new LinkedHashMap<>(producerProperties.getProperties());
        config.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        config.put(ProducerConfig.CLIENT_ID_CONFIG, producerProperties.getClientId());
        config.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        config.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        config.put(ProducerConfig.ACKS_CONFIG, producerProperties.getAcks());
        config.put(ProducerConfig.RETRIES_CONFIG, Integer.MAX_VALUE);
        return config;
    }
}
