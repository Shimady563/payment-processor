package com.shimady.payment.processor.domain.task.execution;

import com.shimady.payment.processor.config.SpringBootIntegrationTest;
import com.shimady.payment.processor.domain.task.execution.config.properties.TaskExecutionProperties;
import com.shimady.payment.processor.domain.task.execution.scheduler.TimedOutExecutionHandlerScheduler;
import com.shimady.payment.processor.domain.task.execution.service.TaskWorkload;
import com.shimady.payment.processor.domain.task.model.TaskStatus;
import com.shimady.payment.processor.domain.task.service.TaskManagementService;
import com.shimady.payment.processor.integration.task.model.CreateTaskRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@SpringBootIntegrationTest(properties = "task.execution.attemptDelayMs=5000")
@Import(TaskExecutionIntegrationTest.WorkloadTestConfiguration.class)
class TaskExecutionIntegrationTest {
    private static final Duration MAX_WAIT = Duration.ofSeconds(60);

    @Autowired
    private TaskManagementService taskService;

    @Autowired
    private NamedParameterJdbcTemplate jdbc;

    @Autowired
    private TaskExecutionProperties properties;

    @Autowired
    private TimedOutExecutionHandlerScheduler timeoutHandler;

    @Autowired
    @Qualifier("testTaskWorkload")
    private TestTaskWorkload workload;

    @AfterEach
    void tearDown() {
        workload.releaseWorkers();
        await().atMost(MAX_WAIT)
                .pollDelay(Duration.ofSeconds(1))
                .untilAsserted(() -> assertThat(awaitTaskCompletion()).isTrue());
    }

    @Test
    void shouldCompleteTaskSuccessfully() {
        UUID messageId = createReadyTask("Successful task", 200);

        await().atMost(MAX_WAIT).untilAsserted(() -> {
            Map<String, Object> task = getTask(messageId);

            assertThat(task.get("status")).isEqualTo(TaskStatus.COMPLETED.name());
            assertThat(task.get("progress")).isEqualTo(100);
            assertThat(task.get("result_description")).isEqualTo("Success");
            assertThat(task.get("attempt")).isEqualTo(1);
            assertThat(task.get("attempt_id")).isNotNull();
            assertThat(task.get("started_at")).isNotNull();
        });
    }

    @Test
    void shouldExecuteTasksConcurrentlyWithoutExceedingPoolSize() {
        int poolSize = properties.getWorkerPoolSize();
        int taskCount = poolSize * 2;

        workload.blockFirst(poolSize);

        List<UUID> messageIds = createReadyTasks(taskCount, 10_000);

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> {
            assertThat(workload.awaitBlockedWorkers(MAX_WAIT)).isTrue();
            assertThat(countTasks(messageIds, TaskStatus.IN_PROGRESS)).isEqualTo(poolSize);
            assertThat(workload.getMaxConcurrentExecutions()).isEqualTo(poolSize);
        });

        workload.releaseWorkers();

        await().atMost(MAX_WAIT).untilAsserted(() ->
                assertThat(countTasks(messageIds, TaskStatus.COMPLETED)).isEqualTo(taskCount)
        );

        assertThat(workload.getMaxConcurrentExecutions()).isLessThanOrEqualTo(poolSize);
    }

    @Test
    void shouldNotExecuteTaskBeforeNextAttemptAt() {
        UUID messageId = createTask("Not ready", 100);

        await().during(Duration.ofSeconds(2))
                .atMost(Duration.ofSeconds(3))
                .untilAsserted(() -> {
                    Map<String, Object> task = getTask(messageId);

                    assertThat(task.get("status"))
                            .isEqualTo(TaskStatus.NEW.name());
                    assertThat(task.get("attempt")).isEqualTo(0);
                    assertThat(task.get("attempt_id")).isNull();
                });
    }

    @Test
    void shouldMarkInterruptedExecutionAsFailed() {
        workload.blockFirst(1);

        UUID messageId = createReadyTask("Interrupted task", 10_000);

        assertThat(workload.awaitBlockedWorkers(MAX_WAIT))
                .isTrue();

        workload.interruptWorkers();

        await().atMost(MAX_WAIT).untilAsserted(() -> {
            Map<String, Object> task = getTask(messageId);

            assertThat(task.get("status")).isEqualTo(TaskStatus.FAILED.name());
            assertThat(task.get("result_description")).isEqualTo("Execution interrupted");
        });
    }

    @Test
    void shouldRecoverTaskAfterLeaseExpiration() {
        UUID messageId = createTask("Expired lease", 10_000);

        UUID attemptId = UUID.randomUUID();

        jdbc.update("""
                update payment.task
                set status = 'IN_PROGRESS',
                    attempt = 1,
                    attempt_id = :attemptId,
                    progress = 50,
                    started_at = current_timestamp - interval '1 minute',
                    lease_until = current_timestamp - interval '1 second'
                where message_id = :messageId
                """, Map.of(
                "messageId", messageId,
                "attemptId", attemptId
        ));

        timeoutHandler.handleTimedOutTasks();

        await().atMost(MAX_WAIT).untilAsserted(() -> {
            Map<String, Object> task = getTask(messageId);

            assertThat(task.get("status")).isEqualTo(TaskStatus.NEW.name());
            assertThat(task.get("attempt")).isEqualTo(1);
            assertThat(task.get("attempt_id")).isNull();
            assertThat(task.get("progress")).isEqualTo(0);
            assertThat(task.get("lease_until")).isNull();
            assertThat(task.get("started_at")).isNull();
        });
    }

    @Test
    void shouldFailTaskWhenMaximumRetriesExceeded() {
        UUID messageId = createTask("Exhausted retries", 10_000);

        UUID attemptId = UUID.randomUUID();

        jdbc.update("""
                update payment.task
                set status = 'IN_PROGRESS',
                    attempt = :attempt,
                    attempt_id = :attemptId,
                    progress = 50,
                    started_at = current_timestamp - interval '1 minute',
                    lease_until = current_timestamp - interval '1 second'
                where message_id = :messageId
                """, Map.of(
                "messageId", messageId,
                "attemptId", attemptId,
                "attempt", properties.getMaxRetryAttempts()
        ));

        timeoutHandler.handleTimedOutTasks();

        await().atMost(MAX_WAIT)
                .pollDelay(Duration.ofSeconds(1))
                .untilAsserted(() -> {
                    Map<String, Object> task = getTask(messageId);

                    assertThat(task.get("result_description")).isEqualTo("Maximum amount of retries exceeded");
                    assertThat(task.get("attempt")).isEqualTo(properties.getMaxRetryAttempts());
                    assertThat(task.get("attempt_id")).isNull();
                    assertThat(task.get("lease_until")).isNull();
                    assertThat(task.get("status")).isEqualTo(TaskStatus.FAILED.name());
                });
    }

    @Test
    void shouldContinueProcessingOtherTasksAfterRuntimeException() {
        workload.failNextWithRuntimeException();

        List<UUID> messageIds = createReadyTasks(2, 200);

        await().atMost(MAX_WAIT).untilAsserted(() -> {
            List<String> statuses = getStatuses(messageIds);

            assertThat(statuses)
                    .contains(TaskStatus.COMPLETED.name())
                    .contains(TaskStatus.IN_PROGRESS.name());
        });
    }

    @Test
    void shouldHandleDataAccessExceptionDuringWorkload() {
        workload.failNextWithDataAccessException();

        List<UUID> messageIds = createReadyTasks(2, 200);

        await().atMost(MAX_WAIT).untilAsserted(() -> {
            List<String> statuses = getStatuses(messageIds);

            assertThat(statuses)
                    .contains(TaskStatus.COMPLETED.name())
                    .contains(TaskStatus.IN_PROGRESS.name());
        });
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

    private UUID createReadyTask(String name, long workloadMs) {
        UUID messageId = createTask(name, workloadMs);
        makeReady(messageId);
        return messageId;
    }

    private List<UUID> createReadyTasks(int count, long workloadMs) {
        List<UUID> messageIds = new ArrayList<>();

        for (int i = 0; i < count; i++) {
            messageIds.add(createTask("Task " + i, workloadMs));
        }

        messageIds.forEach(this::makeReady);

        return messageIds;
    }

    private void makeReady(UUID messageId) {
        jdbc.update("""
                update payment.task
                set next_attempt_at = current_timestamp - interval '1 second'
                where message_id = :messageId
                """, Map.of("messageId", messageId));
    }

    private Map<String, Object> getTask(UUID messageId) {
        return jdbc.queryForMap(
                "select * from payment.task where message_id = :messageId",
                Map.of("messageId", messageId)
        );
    }

    private int countTasks(List<UUID> messageIds, TaskStatus status) {
        return jdbc.queryForObject("""
                        select count(*)
                        from payment.task
                        where message_id in (:messageIds)
                          and status = :status
                        """,
                Map.of(
                        "messageIds", messageIds,
                        "status", status.name()
                ),
                Integer.class
        );
    }

    private List<String> getStatuses(List<UUID> messageIds) {
        return jdbc.queryForList("""
                        select status
                        from payment.task
                        where message_id in (:messageIds)
                        """,
                Map.of("messageIds", messageIds),
                String.class
        );
    }

    private boolean awaitTaskCompletion() {
        return jdbc.queryForObject("""
                select count(*) from payment.task
                where status = 'NEW' 
                    or status = 'IN_PROGRESS'
                """, Map.of(), Integer.class
        ) == 0;
    }

    static class WorkloadTestConfiguration {

        @Bean
        @Primary
        TestTaskWorkload testTaskWorkload() {
            return new TestTaskWorkload();
        }
    }

    static class TestTaskWorkload extends TaskWorkload {

        private final AtomicInteger activeExecutions = new AtomicInteger();
        private final AtomicInteger maxConcurrentExecutions = new AtomicInteger();

        private final AtomicInteger blockingCalls = new AtomicInteger();
        private final AtomicBoolean failNextRuntime = new AtomicBoolean();
        private final AtomicBoolean failNextDataAccess = new AtomicBoolean();

        private final AtomicReference<CountDownLatch> enteredLatch =
                new AtomicReference<>(new CountDownLatch(0));

        private final AtomicReference<CountDownLatch> releaseLatch =
                new AtomicReference<>(new CountDownLatch(0));

        private final java.util.Set<Thread> workerThreads =
                ConcurrentHashMap.newKeySet();

        @Override
        public void execute(long durationMs) throws InterruptedException {
            int active = activeExecutions.incrementAndGet();

            maxConcurrentExecutions.accumulateAndGet(active, Math::max);

            Thread currentThread = Thread.currentThread();
            workerThreads.add(currentThread);

            try {
                if (consumeBlockingCall()) {
                    enteredLatch.get().countDown();
                    releaseLatch.get().await();
                }

                if (failNextRuntime.compareAndSet(true, false)) {
                    throw new IllegalStateException("Simulated workload failure");
                }

                if (failNextDataAccess.compareAndSet(true, false)) {
                    throw new DataAccessResourceFailureException(
                            "Simulated database failure"
                    );
                }

                Thread.sleep(durationMs);
            } finally {
                workerThreads.remove(currentThread);
                activeExecutions.decrementAndGet();
            }
        }

        private boolean consumeBlockingCall() {
            while (true) {
                int remaining = blockingCalls.get();

                if (remaining <= 0) {
                    return false;
                }

                if (blockingCalls.compareAndSet(remaining, remaining - 1)) {
                    return true;
                }
            }
        }

        void blockFirst(int count) {
            blockingCalls.set(count);
            enteredLatch.set(new CountDownLatch(count));
            releaseLatch.set(new CountDownLatch(1));
        }

        boolean awaitBlockedWorkers(Duration timeout) {
            try {
                return enteredLatch.get().await(
                        timeout.toMillis(),
                        TimeUnit.MILLISECONDS
                );
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(e);
            }
        }

        void releaseWorkers() {
            releaseLatch.get().countDown();
        }

        void interruptWorkers() {
            workerThreads.forEach(Thread::interrupt);
        }

        void failNextWithRuntimeException() {
            failNextRuntime.set(true);
        }

        void failNextWithDataAccessException() {
            failNextDataAccess.set(true);
        }

        int getMaxConcurrentExecutions() {
            return maxConcurrentExecutions.get();
        }
    }
}
