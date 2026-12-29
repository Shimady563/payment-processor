
package com.shimady.kafka.common.consumer;

import com.shimady.kafka.common.idempotency.IdempotencyContext;
import com.shimady.kafka.common.idempotency.IdempotencyStrategy;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class KafkaMessageListenerTest {

    private static final String LISTENER_NAME = "test-listener";
    private static final String TOPIC = "test-topic";
    private static final String MESSAGE_ID = "message-123";

    @Mock(strictness = Mock.Strictness.LENIENT)
    private TransactionTemplate transactionTemplate;

    @Mock
    private IdempotencyStrategy idempotencyStrategy;

    @Mock
    private MessageProcessingIntegrationService<TestMessage> messageProcessingService;

    @Mock
    private Acknowledgment acknowledgment;

    private KafkaMessageListener<TestMessage> listener;

    @BeforeEach
    void setUp() {
        listener = new KafkaMessageListener<>(
                idempotencyStrategy,
                transactionTemplate,
                messageProcessingService,
                TestMessage.class
        );

        listener.setBeanName(LISTENER_NAME);

        doAnswer(invocation -> {
            Consumer<TransactionStatus> callback = invocation.getArgument(0);
            callback.accept(mock(TransactionStatus.class));
            return null;
        }).when(transactionTemplate).executeWithoutResult(any());
    }

    @Test
    void shouldProcessMessageSuccessfully() {
        when(idempotencyStrategy.markProcessed(any())).thenReturn(true);

        listener.onMessage(validRecord(), (Acknowledgment) null);

        verify(messageProcessingService).process(any(TestMessage.class));
        verify(idempotencyStrategy).markProcessed(any(IdempotencyContext.class));
        verifyNoInteractions(acknowledgment);
    }

    @Test
    void shouldAcknowledgeMessageAfterSuccessfulProcessing() {
        when(idempotencyStrategy.markProcessed(any())).thenReturn(true);

        listener.onMessage(validRecord(), acknowledgment);

        verify(messageProcessingService).process(any(TestMessage.class));
        verify(idempotencyStrategy).markProcessed(any());
        verify(acknowledgment).acknowledge();
    }

    @Test
    void shouldNotProcessDuplicateMessage() {
        when(idempotencyStrategy.markProcessed(any())).thenReturn(false);

        listener.onMessage(validRecord(), (Acknowledgment) null);

        verifyNoInteractions(messageProcessingService);
    }

    @Test
    void shouldAcknowledgeDuplicateMessage() {
        when(idempotencyStrategy.markProcessed(any())).thenReturn(false);

        listener.onMessage(validRecord(), acknowledgment);

        verify(messageProcessingService, never()).process(any(TestMessage.class));
        verify(acknowledgment).acknowledge();
    }

    @Test
    void shouldNotAcknowledgeWhenAcknowledgmentIsNull() {
        when(idempotencyStrategy.markProcessed(any())).thenReturn(true);

        listener.onMessage(validRecord(), (Acknowledgment) null);

        verify(messageProcessingService).process(any(TestMessage.class));
    }

    @Test
    void shouldThrowExceptionWhenRecordKeyIsNull() {
        ConsumerRecord<String, String> record = new ConsumerRecord<>(
                TOPIC, 0, 0L, null,
                """
                        {"messageId": "message-123", "name": "Test"}
                        """
        );

        assertThatThrownBy(() -> listener.onMessage(record, (Acknowledgment) null))
                .isInstanceOf(DifferentMessageIdException.class);

        verifyNoInteractions(idempotencyStrategy);
        verifyNoInteractions(messageProcessingService);
    }

    @Test
    void shouldThrowExceptionWhenRecordKeyIsBlank() {
        ConsumerRecord<String, String> record = new ConsumerRecord<>(
                TOPIC, 0, 0L, "   ",
                """
                        {"messageId": "message-123", "name": "Test"}
                        """
        );

        assertThatThrownBy(() -> listener.onMessage(record, (Acknowledgment) null))
                .isInstanceOf(DifferentMessageIdException.class);

        verifyNoInteractions(idempotencyStrategy);
        verifyNoInteractions(messageProcessingService);
    }

    @Test
    void shouldThrowExceptionWhenMessageIdsAreDifferent() {
        ConsumerRecord<String, String> record = new ConsumerRecord<>(
                TOPIC, 0, 0L, "different-id",
                """
                        {"messageId": "message-123", "name": "Test"}
                        """
        );

        assertThatThrownBy(() -> listener.onMessage(record, (Acknowledgment) null))
                .isInstanceOf(DifferentMessageIdException.class);

        verifyNoInteractions(idempotencyStrategy);
        verifyNoInteractions(messageProcessingService);
    }

    @Test
    void shouldValidateMessageBeforeComparingMessageIds() {
        ConsumerRecord<String, String> record = new ConsumerRecord<>(
                TOPIC, 0, 0L, MESSAGE_ID, "{\"name\": \"Test\"}"
        );

        assertThatThrownBy(() -> listener.onMessage(record, (Acknowledgment) null))
                .isInstanceOf(ConstraintViolationException.class);

        verifyNoInteractions(idempotencyStrategy);
        verifyNoInteractions(messageProcessingService);
    }

    @Test
    void shouldThrowSerializationExceptionWhenPayloadIsInvalid() {
        ConsumerRecord<String, String> record = new ConsumerRecord<>(
                TOPIC, 0, 0L, MESSAGE_ID, "{invalid-json"
        );

        assertThatThrownBy(() -> listener.onMessage(record, (Acknowledgment) null))
                .isInstanceOf(RuntimeException.class);

        verifyNoInteractions(idempotencyStrategy);
        verifyNoInteractions(messageProcessingService);
    }

    @Test
    void shouldPropagateIdempotencyCheckException() {
        when(idempotencyStrategy.markProcessed(any()))
                .thenThrow(new RuntimeException("Idempotency failed"));

        assertThatThrownBy(() -> listener.onMessage(validRecord(), (Acknowledgment) null))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("Idempotency failed");

        verifyNoInteractions(messageProcessingService);
    }

    @Test
    void shouldPropagateMarkProcessedException() {
        doThrow(new RuntimeException("Mark processed failed"))
                .when(idempotencyStrategy)
                .markProcessed(any());

        assertThatThrownBy(() -> listener.onMessage(validRecord(), (Acknowledgment) null))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("Mark processed failed");

        verifyNoInteractions(messageProcessingService);
    }

    @Test
    void shouldNotAcknowledgeWhenTransactionFails() {
        doThrow(new RuntimeException("Transaction failed"))
                .when(transactionTemplate)
                .executeWithoutResult(any());

        assertThatThrownBy(() ->
                listener.onMessage(validRecord(), acknowledgment)
        ).isInstanceOf(RuntimeException.class)
                .hasMessage("Transaction failed");

        verifyNoInteractions(acknowledgment);
    }

    private ConsumerRecord<String, String> validRecord() {
        return new ConsumerRecord<>(
                TOPIC,
                0,
                0L,
                MESSAGE_ID,
                """
                        {
                            "messageId": "message-123",
                            "name": "Test"
                        }
                        """
        );
    }

    @Getter
    @Setter
    public static class TestMessage implements InputMessage {

        @NotBlank
        private String messageId;
    }

}
