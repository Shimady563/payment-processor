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
import org.springframework.kafka.listener.AcknowledgingMessageListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.transaction.support.TransactionTemplate;

@Slf4j
@RequiredArgsConstructor
public class KafkaMessageListener<T> implements AcknowledgingMessageListener<String, String> {
    private final String listenerName;
    private final IdempotencyStrategy idempotencyStrategy;
    private final TransactionTemplate transactionTemplate;
    private final MessageProcessingIntegrationService<T> messageProcessingService;
    private final Class<T> targetClass;
    private final Serialization serialization;
    private final Validator validator;

    public KafkaMessageListener(
            String listenerName,
            IdempotencyStrategy idempotencyStrategy,
            TransactionTemplate transactionTemplate,
            MessageProcessingIntegrationService<T> messageProcessingService,
            Class<T> targetClass
    ) {
        this.listenerName = listenerName;
        this.idempotencyStrategy = idempotencyStrategy;
        this.transactionTemplate = transactionTemplate;
        this.messageProcessingService = messageProcessingService;
        this.targetClass = targetClass;
        this.serialization = Serialization.JSON;
        validator = new Validator();
    }

    @Override
    public void onMessage(@NonNull ConsumerRecord<String, String> data, @Nullable Acknowledgment acknowledgment) {
        InputMessage message = InputMessage.from(data);
        log.debug("Processing message from [{}] topic. Message key: [{}]", data.topic(), message.messageId());
        transactionTemplate.executeWithoutResult(s -> consume(data.topic(), message));
        if (acknowledgment != null) {
            acknowledgment.acknowledge();
        }
    }

    private void consume(String topic, InputMessage message) {
        IdempotencyContext idempotencyContext = new IdempotencyContext(listenerName, topic, message.messageId());
        if (idempotencyStrategy.isProcessed(idempotencyContext)) {
            log.debug("Skipping duplicated message. Topic: [{}], Idempotency key: [{}]", topic, message.messageId());
            return;
        }
        T serialized = serialization.deserialize(message.payload(), targetClass);
        validator.validate(serialized);
        messageProcessingService.process(serialized);
        idempotencyStrategy.markProcessed(idempotencyContext);
    }
}
