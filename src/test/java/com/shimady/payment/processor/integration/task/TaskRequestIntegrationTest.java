package com.shimady.payment.processor.integration.task;

import com.shimady.kafka.common.idempotency.IdempotencyContext;
import com.shimady.kafka.common.idempotency.JdbcIdempotencyStrategy;
import com.shimady.payment.processor.config.SpringBootIntegrationTest;
import com.shimady.payment.processor.domain.task.model.TaskStatus;
import com.shimady.payment.processor.domain.task.service.TaskManagementService;
import com.shimady.payment.processor.integration.task.model.CreateTaskRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootIntegrationTest
class TaskRequestIntegrationTest {
    public static final int MAX_WAIT_SECONDS = 60;

    @Autowired
    @Qualifier("taskKafkaTemplate")
    private KafkaTemplate<String, String> taskKafkaTemplate;

    @Autowired
    private NamedParameterJdbcTemplate jdbc;

    @Autowired
    private DataSource dataSource;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private TaskManagementService taskService;

    @Value("${task.kafka.consumer.topic}")
    private String topic;

    @Test
    void shouldProcessKafkaMessageAndPersistTask() throws Exception {
        var messageId = UUID.randomUUID();
        var taskName = "Create payment";
        var workloadMinutes = 5L;

        var payload = """
                {
                    "messageId": "%s",
                    "name": "%s",
                    "workloadTime": "PT%sM"
                }
                """.formatted(messageId, taskName, workloadMinutes);

        sendMessageBlocking(messageId, payload);

        await().atMost(Duration.ofSeconds(MAX_WAIT_SECONDS))
                .untilAsserted(() -> {
                    var tasks = getTasksByMessageId(messageId);

                    assertThat(tasks)
                            .hasSize(1);

                    Map<String, Object> task = tasks.getFirst();

                    assertThat(task.get("name"))
                            .isEqualTo(taskName);

                    assertThat(task.get("status"))
                            .isEqualTo(TaskStatus.NEW.name());

                    assertThat(countIdempotencyRows(messageId))
                            .isEqualTo(1);
                });
    }

    @Test
    void shouldNotProcessDuplicateKafkaMessage() throws Exception {
        var messageId = UUID.randomUUID();
        var taskName = "Create payment";

        var payload = """
                {
                    "messageId": "%s",
                    "name": "%s",
                    "workloadTime": "PT5M"
                }
                """.formatted(messageId, taskName);

        sendMessageBlocking(messageId, payload);
        sendMessageBlocking(messageId, payload);

        await().atMost(Duration.ofSeconds(MAX_WAIT_SECONDS))
                .untilAsserted(() -> {
                    var tasks = getTasksByMessageId(messageId);

                    assertThat(tasks)
                            .hasSize(1);

                    assertThat(tasks.getFirst().get("name"))
                            .isEqualTo(taskName);

                    assertThat(countIdempotencyRows(messageId))
                            .isEqualTo(1);
                });
    }

    @Test
    void shouldRollBackIdempotencyMarkWhenTaskCreationFails() {
        UUID messageId = UUID.randomUUID();
        IdempotencyContext context = new IdempotencyContext("rollback-test", topic, messageId.toString());
        JdbcIdempotencyStrategy idempotency = new JdbcIdempotencyStrategy(dataSource, "payment");

        assertThrows(IllegalStateException.class, () ->
                transactionTemplate.executeWithoutResult(status -> {
                    assertThat(idempotency.markProcessed(context)).isTrue();
                    taskService.createTask(new CreateTaskRequest(messageId, "Will be rolled back", Duration.ofSeconds(1)));
                    throw new IllegalStateException("Simulated task persistence failure");
                })
        );

        assertThat(getTasksByMessageId(messageId)).isEmpty();
        assertThat(countIdempotencyRows(messageId)).isZero();

        transactionTemplate.executeWithoutResult(status -> {
            assertThat(idempotency.markProcessed(context)).isTrue();
            taskService.createTask(new CreateTaskRequest(messageId, "Persisted after retry", Duration.ofSeconds(1)));
        });

        assertThat(getTasksByMessageId(messageId)).hasSize(1);
        assertThat(countIdempotencyRows(messageId)).isEqualTo(1);
    }

    private void sendMessageBlocking(
            UUID messageId,
            String payload
    ) throws Exception {

        CompletableFuture<SendResult<String, String>> future =
                taskKafkaTemplate.send(
                        topic,
                        messageId.toString(),
                        payload
                );

        future.get(60, TimeUnit.SECONDS);
    }

    private List<Map<String, Object>> getTasksByMessageId(UUID messageId) {
        return jdbc.queryForList(
                """
                        select * from payment.task t
                        where t.message_id = :messageId
                        """,
                Map.of("messageId", messageId)
        );
    }

    private int countIdempotencyRows(UUID messageId) {
        return jdbc.queryForObject(
                """
                        select count(*)
                        from payment.processed_message pm
                        where pm.message_key = :messageKey
                        """,
                Map.of("messageKey", messageId.toString()),
                Integer.class
        );
    }
}
