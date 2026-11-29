package com.shimady.kafka.common.consumer;

import com.shimady.kafka.common.idempotency.IdempotencyContext;
import com.shimady.kafka.common.idempotency.IdempotencyStrategy;
import com.shimady.kafka.common.serialization.Serialization;
import com.shimady.kafka.common.validation.Validator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.BeanNameAware;
import org.springframework.kafka.listener.AcknowledgingMessageListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

@Slf4j
@RequiredArgsConstructor
public class KafkaMessageListener<T extends InputMessage> implements AcknowledgingMessageListener<String, String>,
        BeanNameAware {
    private final IdempotencyStrategy idempotencyStrategy;
    private final TransactionTemplate transactionTemplate;
    private final MessageProcessingIntegrationService<T> messageProcessingService;
    private final Class<T> targetClass;
    private final Serialization serialization;
    private final Validator validator;

    private String listenerName;

    public KafkaMessageListener(
            @NonNull IdempotencyStrategy idempotencyStrategy,
            @NonNull TransactionTemplate transactionTemplate,
            @NonNull MessageProcessingIntegrationService<T> messageProcessingService,
            @NonNull Class<T> targetClass
    ) {
        this.idempotencyStrategy = idempotencyStrategy;
        this.transactionTemplate = transactionTemplate;
        this.messageProcessingService = messageProcessingService;
        this.targetClass = targetClass;
        this.serialization = Serialization.JSON;
        this.validator = new Validator();
        this.listenerName = "defaultListener";
    }

    @Override
    public void onMessage(@NonNull ConsumerRecord<String, String> data, @Nullable Acknowledgment acknowledgment) {
        log.debug("Processing message from [{}] topic and partition [{}].", data.topic(), data.partition());
        transactionTemplate.executeWithoutResult(s -> consume(data.topic(), data));
        if (acknowledgment != null) {
            acknowledgment.acknowledge();
        }
    }

    private void consume(String topic, ConsumerRecord<String, String> record) {
        T message = serialization.deserialize(record.value(), targetClass);

        if (!StringUtils.hasText(record.key()) || !message.getMessageId().equals(record.key())) {
            throw new DifferentMessageIdException("Id from record key: %s, and record: %s, are different"
                    .formatted(record.key(), message.getMessageId()));
        }

        IdempotencyContext idempotencyContext = new IdempotencyContext(listenerName, topic, message.getMessageId());
        if (!idempotencyStrategy.markProcessed(idempotencyContext)) {
            log.debug("Skipping duplicated record. Topic: [{}], Idempotency key: [{}]", topic, message.getMessageId());
            return;
        }
        validator.validate(message);
        messageProcessingService.process(message);
    }

    @Override
    public void setBeanName(@NonNull String name) {
        this.listenerName = name;
    }
}
