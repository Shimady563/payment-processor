package com.shimady.kafka.common.config;

import com.shimady.kafka.common.consumer.DifferentMessageIdException;
import com.shimady.kafka.common.consumer.InputMessage;
import com.shimady.kafka.common.consumer.KafkaMessageListener;
import com.shimady.kafka.common.consumer.LoggingConsumerRecordRecoverer;
import com.shimady.kafka.common.serialization.SerializationException;
import jakarta.validation.ConstraintViolationException;
import lombok.experimental.UtilityClass;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.kafka.core.*;
import org.springframework.kafka.listener.*;
import org.springframework.kafka.support.ExponentialBackOffWithMaxRetries;
import org.springframework.util.backoff.BackOff;

import java.util.LinkedHashMap;
import java.util.Map;

@UtilityClass
public class KafkaConfigUtil {

    public static ProducerFactory<String, String> createProducerFactory(
            String bootstrapServers,
            ProducerProperties producerProperties
    ) {
        Map<String, Object> config = buildProducerConfig(bootstrapServers, producerProperties);
        return new DefaultKafkaProducerFactory<>(config);
    }

    public static <T extends InputMessage> ConcurrentMessageListenerContainer<String, String> createListenerContainer(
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
        return createListenerContainer(
                properties,
                consumerFactory,
                containerProperties,
                messageListener,
                createErrorHandler(properties, new LoggingConsumerRecordRecoverer())
        );
    }

    public static <T extends InputMessage> ConcurrentMessageListenerContainer<String, String> createRecoveringListenerContainer(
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
        return createListenerContainer(
                consumerProperties,
                consumerFactory,
                containerProperties,
                messageListener,
                createErrorHandler(
                        consumerProperties,
                        createRecoverer(
                                bootstrapServers,
                                consumerProperties,
                                producerProperties)
                )
        );
    }

    public static <T extends InputMessage> ConcurrentMessageListenerContainer<String, String> createListenerContainer(
            ConsumerProperties consumerProperties,
            ConsumerFactory<String, String> consumerFactory,
            ContainerProperties containerProperties,
            KafkaMessageListener<T> messageListener,
            CommonErrorHandler errorHandler
    ) {
        ConcurrentMessageListenerContainer<String, String> container = new ConcurrentMessageListenerContainer<>(
                consumerFactory,
                containerProperties
        );
        container.setupMessageListener(messageListener);
        container.setConcurrency(consumerProperties.getConcurrency());
        container.setCommonErrorHandler(errorHandler);
        return container;
    }

    private static CommonErrorHandler createErrorHandler(
            ConsumerProperties consumerProperties,
            ConsumerRecordRecoverer recoverer
    ) {
        int maxRetryAttempts = consumerProperties.getMaxRetryAttempts();
        BackOff backOff = new ExponentialBackOffWithMaxRetries(maxRetryAttempts);
        DefaultErrorHandler errorHandler = new DefaultErrorHandler(recoverer, backOff);
        errorHandler.addNotRetryableExceptions(
                SerializationException.class,
                ConstraintViolationException.class,
                DifferentMessageIdException.class
        );
        return errorHandler;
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
        Map<String, Object> config = new LinkedHashMap<>(consumerProperties.getAdditionalProps());
        config.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        config.put(ConsumerConfig.GROUP_ID_CONFIG, consumerProperties.getGroupId());
        config.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        config.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        config.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, consumerProperties.getAutoOffsetReset());
        config.put(ConsumerConfig.MAX_POLL_RECORDS_CONFIG, consumerProperties.getMaxPollRecords());
        return config;
    }

    private static Map<String, Object> buildProducerConfig(String bootstrapServers, ProducerProperties producerProperties) {
        Map<String, Object> config = new LinkedHashMap<>(producerProperties.getAdditionalProps());
        config.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        config.put(ProducerConfig.CLIENT_ID_CONFIG, producerProperties.getClientId());
        config.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        config.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        config.put(ProducerConfig.ACKS_CONFIG, producerProperties.getAcks());
        config.put(ProducerConfig.RETRIES_CONFIG, producerProperties.getRetries());
        config.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, producerProperties.getEnableIdempotence());
        return config;
    }
}
