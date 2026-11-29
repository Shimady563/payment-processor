package com.shimady.payment.processor.integration.task;

import com.shimady.payment.processor.config.BaseTestcontainersTest;
import com.shimady.payment.processor.domain.task.model.TaskStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@SpringBootTest
class TaskIntegrationTest implements BaseTestcontainersTest {
    public static final int MAX_WAIT_SECONDS = 60;

    @Autowired
    @Qualifier("taskKafkaTemplate")
    private KafkaTemplate<String, String> taskKafkaTemplate;

    @Autowired
    private NamedParameterJdbcTemplate jdbc;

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