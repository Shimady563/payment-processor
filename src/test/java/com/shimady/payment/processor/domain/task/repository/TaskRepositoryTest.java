package com.shimady.payment.processor.domain.task.repository;

import com.shimady.payment.processor.config.DataJpaIntegrationTest;
import com.shimady.payment.processor.domain.task.model.Task;
import com.shimady.payment.processor.domain.task.model.TaskStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaIntegrationTest
class TaskRepositoryTest {
    private static final ZoneId ZONE = ZoneId.of("UTC");
    private static final ZonedDateTime NOW =
            ZonedDateTime.ofInstant(Instant.parse("2026-12-04T10:00:00Z"), ZONE);
    private static final int BATCH_SIZE = 2;
    private static final int LEASE_FOR_SEC = 30;

    @Autowired
    private TaskRepository repository;

    @Autowired
    private TestEntityManager entityManager;

    @Test
    void shouldFindEarliestReadyTask() {
        Task firstTask = saveTask(
                TaskStatus.NEW,
                NOW.minusSeconds(10),
                0,
                null,
                null
        );

        saveTask(
                TaskStatus.NEW,
                NOW.minusSeconds(5),
                0,
                null,
                null
        );

        saveTask(
                TaskStatus.NEW,
                NOW.plusSeconds(10),
                0,
                null,
                null
        );

        saveTask(
                TaskStatus.IN_PROGRESS,
                NOW.minusSeconds(10),
                0,
                NOW.plusSeconds(30),
                UUID.randomUUID()
        );

        var result = repository.findReadyForProcessing(NOW);

        assertTrue(result.isPresent());
        assertEquals(firstTask.getId(), result.orElseThrow().getId());
    }

    @Test
    void shouldReturnEmptyWhenNoReadyTaskExists() {
        saveTask(
                TaskStatus.NEW,
                NOW.plusSeconds(10),
                0,
                null,
                null
        );

        saveTask(
                TaskStatus.IN_PROGRESS,
                NOW.minusSeconds(10),
                0,
                NOW.plusSeconds(30),
                UUID.randomUUID()
        );

        assertTrue(repository.findReadyForProcessing(NOW).isEmpty());
    }

    @Test
    void shouldUpdateProgressAndExtendLease() {
        UUID attemptId = UUID.randomUUID();

        Task task = saveTask(
                TaskStatus.IN_PROGRESS,
                NOW,
                10,
                NOW.plusSeconds(5),
                attemptId
        );

        long originalVersion = versionOf(task);

        int updatedRows = repository.updateProgress(
                task.getId(),
                attemptId,
                TaskStatus.IN_PROGRESS,
                40,
                NOW.plusSeconds(LEASE_FOR_SEC),
                NOW
        );

        assertEquals(1, updatedRows);

        entityManager.clear();

        Task updatedTask = findTask(task.getId());

        assertEquals(40, updatedTask.getProgress());
        assertEquals(NOW.plusSeconds(LEASE_FOR_SEC).toInstant(), updatedTask.getLeaseUntil().toInstant());
        assertEquals(originalVersion + 1, versionOf(updatedTask));
    }

    @Test
    void shouldNotUpdateProgressWhenLeaseHasExpired() {
        UUID attemptId = UUID.randomUUID();

        Task task = saveTask(
                TaskStatus.IN_PROGRESS,
                NOW,
                10,
                NOW.minusSeconds(1),
                attemptId
        );

        int updatedRows = repository.updateProgress(
                task.getId(),
                attemptId,
                TaskStatus.IN_PROGRESS,
                40,
                NOW.plusSeconds(LEASE_FOR_SEC),
                NOW
        );

        assertEquals(0, updatedRows);

        entityManager.clear();

        Task unchangedTask = findTask(task.getId());

        assertEquals(10, unchangedTask.getProgress());
        assertEquals(NOW.minusSeconds(1).toInstant(), unchangedTask.getLeaseUntil().toInstant());
    }

    @Test
    void shouldNotUpdateProgressWhenProgressWouldDecrease() {
        UUID attemptId = UUID.randomUUID();

        Task task = saveTask(
                TaskStatus.IN_PROGRESS,
                NOW,
                50,
                NOW.plusSeconds(10),
                attemptId
        );

        int updatedRows = repository.updateProgress(
                task.getId(),
                attemptId,
                TaskStatus.IN_PROGRESS,
                40,
                NOW.plusSeconds(LEASE_FOR_SEC),
                NOW
        );

        assertEquals(0, updatedRows);

        entityManager.clear();

        assertEquals(50, findTask(task.getId()).getProgress());
    }

    @Test
    void shouldNotUpdateProgressForAnotherAttempt() {
        UUID attemptId = UUID.randomUUID();

        Task task = saveTask(
                TaskStatus.IN_PROGRESS,
                NOW,
                10,
                NOW.plusSeconds(10),
                attemptId
        );

        int updatedRows = repository.updateProgress(
                task.getId(),
                UUID.randomUUID(),
                TaskStatus.IN_PROGRESS,
                40,
                NOW.plusSeconds(LEASE_FOR_SEC),
                NOW
        );

        assertEquals(0, updatedRows);

        entityManager.clear();

        assertEquals(10, findTask(task.getId()).getProgress());
    }

    @Test
    void shouldNotUpdateProgressWhenTaskIsNotInProgress() {
        Task task = saveTask(
                TaskStatus.NEW,
                NOW,
                10,
                NOW.plusSeconds(10),
                UUID.randomUUID()
        );

        int updatedRows = repository.updateProgress(
                task.getId(),
                task.getAttemptId(),
                TaskStatus.IN_PROGRESS,
                40,
                NOW.plusSeconds(LEASE_FOR_SEC),
                NOW
        );

        assertEquals(0, updatedRows);
    }

    @Test
    void shouldUpdateTaskResult() {
        UUID attemptId = UUID.randomUUID();
        String result = "Task completed successfully";

        Task task = saveTask(
                TaskStatus.IN_PROGRESS,
                NOW,
                50,
                NOW.plusSeconds(10),
                attemptId
        );

        long originalVersion = versionOf(task);

        int updatedRows = repository.updateResult(
                task.getId(),
                attemptId,
                TaskStatus.IN_PROGRESS,
                TaskStatus.COMPLETED,
                100,
                result,
                NOW
        );

        assertEquals(1, updatedRows);

        entityManager.clear();

        Task updatedTask = findTask(task.getId());

        assertEquals(TaskStatus.COMPLETED, updatedTask.getStatus());
        assertEquals(100, updatedTask.getProgress());
        assertEquals(result, updatedTask.getResultDescription());
        assertEquals(NOW.toInstant(), updatedTask.getFinishedAt().toInstant());
        assertEquals(originalVersion + 1, versionOf(updatedTask));
    }

    @Test
    void shouldNotUpdateResultForAnotherAttempt() {
        UUID attemptId = UUID.randomUUID();

        Task task = saveTask(
                TaskStatus.IN_PROGRESS,
                NOW,
                50,
                NOW.plusSeconds(10),
                attemptId
        );

        int updatedRows = repository.updateResult(
                task.getId(),
                UUID.randomUUID(),
                TaskStatus.IN_PROGRESS,
                TaskStatus.COMPLETED,
                100,
                "Success",
                NOW
        );

        assertEquals(0, updatedRows);

        entityManager.clear();

        Task unchangedTask = findTask(task.getId());

        assertEquals(TaskStatus.IN_PROGRESS, unchangedTask.getStatus());
        assertEquals(50, unchangedTask.getProgress());
    }

    @Test
    void shouldNotUpdateResultWhenProgressWouldDecrease() {
        UUID attemptId = UUID.randomUUID();

        Task task = saveTask(
                TaskStatus.IN_PROGRESS,
                NOW,
                50,
                NOW.plusSeconds(10),
                attemptId
        );

        int updatedRows = repository.updateResult(
                task.getId(),
                attemptId,
                TaskStatus.IN_PROGRESS,
                TaskStatus.COMPLETED,
                40,
                "Success",
                NOW
        );

        assertEquals(0, updatedRows);

        entityManager.clear();

        Task unchangedTask = findTask(task.getId());

        assertEquals(TaskStatus.IN_PROGRESS, unchangedTask.getStatus());
        assertEquals(50, unchangedTask.getProgress());
    }

    @Test
    void shouldFindTimedOutTasksInIdOrderAndRespectBatchSize() {
        Task firstTask = saveTask(
                TaskStatus.IN_PROGRESS,
                NOW,
                20,
                NOW.minusSeconds(30),
                UUID.randomUUID()
        );

        Task secondTask = saveTask(
                TaskStatus.IN_PROGRESS,
                NOW,
                40,
                NOW.minusSeconds(20),
                UUID.randomUUID()
        );

        saveTask(
                TaskStatus.IN_PROGRESS,
                NOW,
                60,
                NOW.minusSeconds(10),
                UUID.randomUUID()
        );

        saveTask(
                TaskStatus.IN_PROGRESS,
                NOW,
                80,
                NOW.plusSeconds(30),
                UUID.randomUUID()
        );

        saveTask(
                TaskStatus.NEW,
                NOW,
                0,
                NOW.minusSeconds(30),
                null
        );

        List<Task> timedOutTasks = repository.findTimedOut(NOW, BATCH_SIZE);

        assertEquals(BATCH_SIZE, timedOutTasks.size());
        assertEquals(firstTask.getId(), timedOutTasks.get(0).getId());
        assertEquals(secondTask.getId(), timedOutTasks.get(1).getId());
    }

    @Test
    void shouldReturnEmptyWhenNoTasksHaveTimedOut() {
        saveTask(
                TaskStatus.IN_PROGRESS,
                NOW,
                20,
                NOW.plusSeconds(30),
                UUID.randomUUID()
        );

        saveTask(
                TaskStatus.NEW,
                NOW,
                0,
                NOW.minusSeconds(30),
                null
        );

        assertTrue(repository.findTimedOut(NOW, BATCH_SIZE).isEmpty());
    }

    @Test
    void shouldDeleteOnlyFinishedTasksOlderThanRetentionDate() {
        Task oldNewTask = saveTask(TaskStatus.NEW, NOW.minusDays(400), 0, null, null);
        Task oldInProgressTask = saveTask(
                TaskStatus.IN_PROGRESS, NOW.minusDays(400), 50, NOW.plusSeconds(30), UUID.randomUUID());
        Task oldCompletedTask = saveTask(TaskStatus.COMPLETED, NOW, 100, null, null);
        oldCompletedTask.setFinishedAt(NOW.minusDays(400));
        repository.saveAndFlush(oldCompletedTask);

        Task recentCompletedTask = saveTask(TaskStatus.COMPLETED, NOW, 100, null, null);
        recentCompletedTask.setFinishedAt(NOW.minusDays(1));
        repository.saveAndFlush(recentCompletedTask);

        assertEquals(1, repository.deleteFinishedBefore(NOW.minusDays(365)));

        entityManager.clear();
        assertTrue(repository.existsById(oldNewTask.getId()));
        assertTrue(repository.existsById(oldInProgressTask.getId()));
        assertTrue(repository.existsById(recentCompletedTask.getId()));
        assertTrue(repository.findById(oldCompletedTask.getId()).isEmpty());
    }

    private Task saveTask(
            TaskStatus status,
            ZonedDateTime nextAttemptAt,
            int progress,
            ZonedDateTime leaseUntil,
            UUID attemptId
    ) {
        Task task = new Task();
        task.setMessageId(UUID.randomUUID());
        task.setName("test-task");
        task.setWorkloadTime(Duration.ofSeconds(10));
        task.setStatus(status);
        task.setAttempt(status == TaskStatus.IN_PROGRESS ? 1 : 0);
        task.setProgress(progress);
        task.setNextAttemptAt(nextAttemptAt);
        task.setLeaseUntil(leaseUntil);
        task.setAttemptId(attemptId);

        return repository.saveAndFlush(task);
    }

    private Task findTask(Long id) {
        return repository.findById(id).orElseThrow();
    }

    private long versionOf(Task task) {
        return task.getOptimisticLockingVersion();
    }
}
