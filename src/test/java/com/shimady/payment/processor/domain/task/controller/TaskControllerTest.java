package com.shimady.payment.processor.domain.task.controller;

import com.shimady.payment.processor.config.SpringBootIntegrationTest;
import com.shimady.payment.processor.domain.task.controller.dto.TaskDto;
import com.shimady.payment.processor.domain.task.model.TaskStatus;
import com.shimady.payment.processor.domain.task.service.TaskManagementService;
import com.shimady.payment.processor.integration.task.model.CreateTaskRequest;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.namedparam.EmptySqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.test.web.servlet.client.RestTestClient;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;

import static com.shimady.payment.processor.util.KeycloakUtil.getAccessToken;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@AutoConfigureRestTestClient
@SpringBootIntegrationTest(properties = "task.execution.enabled=false")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class TaskControllerTest {
    private static final String GET_TASKS_URI = "/tasks";
    private static final String RESCHEDULE_TASK_URI = "/tasks/%d/reschedule";

    @Autowired
    private RestTestClient restTestClient;

    @Autowired
    private TaskManagementService taskService;

    @Autowired
    private NamedParameterJdbcTemplate jdbc;

    private UUID taskMessageId;
    private Long taskId;

    private String adminToken;
    private String userToken;

    @BeforeAll
    void setUpBeforeAll() {
        taskMessageId = createTask("Test task", 10);
        taskId = getTaskId(taskMessageId);
    }

    @BeforeEach
    void setUp() {
        adminToken = getAccessToken("test-admin", "test-admin-password");
        userToken = getAccessToken("test-user", "test-password");
    }

    @Test
    @Order(1)
    void shouldGetTaskById() {
        var getResult = restTestClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path(GET_TASKS_URI)
                        .queryParam("id", taskId)
                        .build())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(TaskDto.class)
                .returnResult();

        TaskDto taskDto = getResult.getResponseBody();
        assertNotNull(taskDto);
        assertEquals(taskId, taskDto.id());
        assertEquals("Test task", taskDto.name());
        assertEquals(TaskStatus.NEW, taskDto.status());
        assertEquals(taskMessageId, taskDto.messageId());
    }

    @Test
    @Order(2)
    void shouldGetTaskByMessageId() {
        var getResult = restTestClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path(GET_TASKS_URI)
                        .queryParam("messageId", taskMessageId)
                        .build())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(TaskDto.class)
                .returnResult();

        TaskDto taskDto = getResult.getResponseBody();
        assertNotNull(taskDto);
        assertEquals(taskMessageId, taskDto.messageId());
        assertEquals("Test task", taskDto.name());
    }

    @Test
    @Order(3)
    void shouldReturn400WhenBothParamsAreNull() {
        restTestClient.get()
                .uri(GET_TASKS_URI)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .exchange()
                .expectStatus()
                .isBadRequest();
    }

    @Test
    @Order(4)
    void shouldReturn404WhenTaskNotFoundById() {
        restTestClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path(GET_TASKS_URI)
                        .queryParam("id", 9999)
                        .build())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .exchange()
                .expectStatus()
                .isNotFound();
    }

    @Test
    @Order(5)
    void shouldReturn404WhenTaskNotFoundByMessageId() {
        UUID nonExistentMessageId = UUID.randomUUID();

        restTestClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path(GET_TASKS_URI)
                        .queryParam("messageId", nonExistentMessageId)
                        .build())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .exchange()
                .expectStatus()
                .isNotFound();
    }

    @Test
    @Order(6)
    void shouldRescheduleFailedTaskSuccessfully() {
        Long failedTaskId = createFailedTask();

        restTestClient.post()
                .uri(RESCHEDULE_TASK_URI.formatted(failedTaskId))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .exchange()
                .expectStatus()
                .isNoContent();

        var verifyResult = restTestClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path(GET_TASKS_URI)
                        .queryParam("id", failedTaskId)
                        .build())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(TaskDto.class)
                .returnResult();

        TaskDto rescheduledTask = verifyResult.getResponseBody();
        assertNotNull(rescheduledTask);
        assertEquals(failedTaskId, rescheduledTask.id());
        assertEquals(TaskStatus.NEW, rescheduledTask.status());
    }

    @Test
    @Order(7)
    void shouldReturn404WhenReschedulingNonExistentTask() {
        restTestClient.post()
                .uri(RESCHEDULE_TASK_URI.formatted(999999L))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .exchange()
                .expectStatus()
                .isNotFound();
    }

    @Test
    @Order(8)
    void shouldReturn404WhenReschedulingNonFailedTask() {
        restTestClient.post()
                .uri(RESCHEDULE_TASK_URI.formatted(taskId))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .exchange()
                .expectStatus()
                .isNotFound();
    }

    @Test
    @Order(9)
    void shouldReturn401WhenNoTokenProvided() {
        restTestClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path(GET_TASKS_URI)
                        .queryParam("id", taskId)
                        .build())
                .exchange()
                .expectStatus()
                .isUnauthorized();
    }

    @Test
    @Order(10)
    void shouldReturn401WhenInvalidTokenProvided() {
        restTestClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path(GET_TASKS_URI)
                        .queryParam("id", taskId)
                        .build())
                .header(HttpHeaders.AUTHORIZATION, "Bearer invalid.token")
                .exchange()
                .expectStatus()
                .isUnauthorized();
    }

    @Test
    @Order(12)
    void shouldReturn403WhenUserLacksRescheduleTaskPermission() {
        restTestClient.post()
                .uri(RESCHEDULE_TASK_URI.formatted(taskId))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + userToken)
                .exchange()
                .expectStatus()
                .isForbidden();
    }

    private Long createFailedTask() {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update("""
                        INSERT INTO payment.task (id, message_id, name, status, workload_time,
                                                        created_at, next_attempt_at, attempt,
                                                        started_at, finished_at, lease_until,
                                                        attempt_id, progress, result_description,
                                                        optimistic_locking_version)
                        VALUES (nextval('task_id_seq'),
                                'e5f6a7b8-c9d0-4e1f-2a3b-4c5d6e7f8a9b',
                                'Process payment for order 1004',
                                'FAILED',
                                10,
                                '2026-12-09 07:00:00+03',
                                '2026-12-09 09:45:00+03',
                                1,
                                '2026-12-09 09:44:58+03', '2026-12-09 09:45:00+03', NULL,
                                NULL, 40, 'Unexpected error',
                                2);
                        """,
                new EmptySqlParameterSource(),
                keyHolder);
        return (Long) keyHolder.getKeys().get("id");
    }

    private Long getTaskId(UUID messageId) {
        return jdbc.queryForObject("""
                        select t.id
                        from payment.task t
                        where t.message_id = :messageId
                        """,
                Map.of("messageId", messageId),
                Long.class);
    }

    private UUID createTask(String name, long workloadMs) {
        UUID messageId = UUID.randomUUID();

        taskService.createTask(new CreateTaskRequest(
                messageId,
                name,
                Duration.ofMillis(workloadMs)
        ));

        return messageId;
    }
}
