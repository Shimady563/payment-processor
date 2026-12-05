package com.shimady.payment.processor.integration.task.config;

import com.shimady.kafka.common.config.KafkaConfigUtil;
import com.shimady.kafka.common.consumer.KafkaMessageListener;
import com.shimady.kafka.common.consumer.MessageProcessingIntegrationService;
import com.shimady.kafka.common.idempotency.IdempotencyStrategy;
import com.shimady.kafka.common.idempotency.JdbcIdempotencyStrategy;
import com.shimady.payment.processor.integration.task.config.properties.TaskIntegrationProperties;
import com.shimady.payment.processor.domain.common.repository.DbConst;
import com.shimady.payment.processor.integration.task.dto.TaskRequestDto;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.ConcurrentMessageListenerContainer;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;

@Configuration
@ConditionalOnProperty(value = "task.kafka.enabled", havingValue = "true")
public class TaskKafkaConfig {

    @Bean
    KafkaTemplate<String, String> taskKafkaTemplate(TaskIntegrationProperties properties) {
        return new KafkaTemplate<>(
                KafkaConfigUtil.createProducerFactory(properties.getBootstrapServers(), properties.getProducer())
        );
    }

    @Bean
    ConcurrentMessageListenerContainer<String, String> taskMessageListenerContainer(
            TaskIntegrationProperties properties,
            KafkaMessageListener<TaskRequestDto> messageListener
    ) {
        return KafkaConfigUtil.createRecoveringListenerContainer(
                properties.getBootstrapServers(),
                properties.getConsumer(),
                properties.getProducer(),
                messageListener
        );
    }

    @Bean
    KafkaMessageListener<TaskRequestDto> taskKafkaMessageListener(
            DataSource dataSource,
            TransactionTemplate transactionTemplate,
            MessageProcessingIntegrationService<TaskRequestDto> messageProcessingService
    ) {
        IdempotencyStrategy idempotencyStrategy = new JdbcIdempotencyStrategy(dataSource, DbConst.SCHEMA);
        return new KafkaMessageListener<>(
                idempotencyStrategy,
                transactionTemplate,
                messageProcessingService,
                TaskRequestDto.class
        );
    }
}
