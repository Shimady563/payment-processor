package com.shimady.payment.processor.domain.task.service;

import com.shimady.payment.processor.domain.task.exception.TaskNotFoundException;
import com.shimady.payment.processor.domain.task.exception.TaskNotRescheduledException;
import com.shimady.payment.processor.domain.task.execution.config.properties.TaskExecutionProperties;
import com.shimady.payment.processor.domain.task.execution.model.TaskExecution;
import com.shimady.payment.processor.domain.task.model.Task;
import com.shimady.payment.processor.domain.task.model.TaskStatus;
import com.shimady.payment.processor.domain.task.repository.TaskRepository;
import com.shimady.payment.processor.integration.task.model.CreateTaskRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TaskManagementServiceTest {
    private static final ZoneId ZONE = ZoneId.of("UTC");
    private static final ZonedDateTime NOW =
            ZonedDateTime.ofInstant(Instant.parse("2026-12-04T10:00:00Z"), ZONE);
    private static final Clock CLOCK = Clock.fixed(NOW.toInstant(), ZONE);
    private static final int LEASE_FOR_SEC = 30;
    private static final int MAX_RETRY_ATTEMPTS = 3;
    private static final int TIMEOUT_BATCH_SIZE = 100;
    private static final int ATTEMPT_DELAY_MS = 100;

    @Mock
    private TaskRepository repository;

    private TaskManagementService taskService;

    @BeforeEach
    void setUp() {
        TaskExecutionProperties properties = new TaskExecutionProperties();
        properties.setLeaseForSec(LEASE_FOR_SEC);
        properties.setMaxRetryAttempts(MAX_RETRY_ATTEMPTS);
        properties.setAttemptDelayMs(ATTEMPT_DELAY_MS);

        TaskExecutionProperties.Timeout timeout = new TaskExecutionProperties.Timeout();
        timeout.setBatchSize(TIMEOUT_BATCH_SIZE);
        properties.setTimeout(timeout);

        taskService = new TaskManagementServiceImpl(repository, CLOCK, properties);
    }

    @Test
    void shouldCreateTask() {
        UUID messageId = UUID.randomUUID();
        String name = "test-task";
        Duration workloadTime = Duration.ofSeconds(10);

        CreateTaskRequest request = mock(CreateTaskRequest.class);
        when(request.messageId()).thenReturn(messageId);
        when(request.name()).thenReturn(name);
        when(request.workloadTime()).thenReturn(workloadTime);

        taskService.createTask(request);

        ArgumentCaptor<Task> taskCaptor = ArgumentCaptor.forClass(Task.class);
        verify(repository).save(taskCaptor.capture());

        Task savedTask = taskCaptor.getValue();

        assertEquals(messageId, savedTask.getMessageId());
        assertEquals(name, savedTask.getName());
        assertEquals(workloadTime, savedTask.getWorkloadTime());
        assertEquals(TaskStatus.NEW, savedTask.getStatus());
        assertEquals(0, savedTask.getAttempt());
        assertEquals(0, savedTask.getProgress());
        assertEquals(NOW.plus(ATTEMPT_DELAY_MS, ChronoUnit.MILLIS), savedTask.getNextAttemptAt());
    }

    @Test
    void shouldReturnReadyTaskAndMarkItAsInProgress() {
        Task task = createTask();
        task.setAttempt(1);

        when(repository.findReadyForProcessing(NOW)).thenReturn(Optional.of(task));
        when(repository.saveAndFlush(task)).thenReturn(task);

        Optional<TaskExecution> result = taskService.getReadyTask();

        assertTrue(result.isPresent());

        TaskExecution execution = result.orElseThrow();

        assertEquals(task.getId(), execution.taskId());
        assertEquals(task.getMessageId(), execution.messageId());
        assertEquals(task.getWorkloadTime(), execution.workloadTime());
        assertEquals(task.getAttemptId(), execution.id());

        assertEquals(TaskStatus.IN_PROGRESS, task.getStatus());
        assertEquals(2, task.getAttempt());
        assertEquals(NOW, task.getStartedAt());
        assertEquals(NOW.plus(ATTEMPT_DELAY_MS, ChronoUnit.MILLIS), task.getNextAttemptAt());
        assertEquals(NOW.plusSeconds(LEASE_FOR_SEC), task.getLeaseUntil());
        assertNotNull(task.getAttemptId());

        verify(repository).saveAndFlush(task);
    }

    @Test
    void shouldReturnEmptyWhenNoReadyTaskExists() {
        when(repository.findReadyForProcessing(NOW)).thenReturn(Optional.empty());

        Optional<TaskExecution> result = taskService.getReadyTask();

        assertTrue(result.isEmpty());

        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void shouldUpdateTaskProgressWhenRepositoryUpdatesOneRow() {
        Long taskId = 1L;
        UUID attemptId = UUID.randomUUID();
        int progress = 50;

        when(repository.updateProgress(
                eq(taskId),
                eq(attemptId),
                eq(TaskStatus.IN_PROGRESS),
                eq(progress),
                eq(NOW.plusSeconds(LEASE_FOR_SEC)),
                eq(NOW)
        )).thenReturn(1);

        boolean updated = taskService.updateTaskProgress(taskId, attemptId, progress);

        assertTrue(updated);

        verify(repository).updateProgress(
                taskId,
                attemptId,
                TaskStatus.IN_PROGRESS,
                progress,
                NOW.plusSeconds(LEASE_FOR_SEC),
                NOW
        );
    }

    @Test
    void shouldReturnFalseWhenTaskProgressWasNotUpdated() {
        Long taskId = 1L;
        UUID attemptId = UUID.randomUUID();

        when(repository.updateProgress(
                anyLong(),
                any(UUID.class),
                any(TaskStatus.class),
                anyInt(),
                any(ZonedDateTime.class),
                any(ZonedDateTime.class)
        )).thenReturn(0);

        boolean updated = taskService.updateTaskProgress(taskId, attemptId, 50);

        assertFalse(updated);
    }

    @Test
    void shouldUpdateTaskResultWhenRepositoryUpdatesOneRow() {
        Long taskId = 1L;
        UUID attemptId = UUID.randomUUID();
        TaskStatus resultingStatus = TaskStatus.COMPLETED;
        int progress = 100;
        String result = "Success";

        when(repository.updateResult(
                eq(taskId),
                eq(attemptId),
                eq(TaskStatus.IN_PROGRESS),
                eq(resultingStatus),
                eq(progress),
                eq(result),
                eq(NOW)
        )).thenReturn(1);

        boolean updated = taskService.updateTaskResult(
                taskId, attemptId, resultingStatus, progress, result);

        assertTrue(updated);

        verify(repository).updateResult(
                taskId,
                attemptId,
                TaskStatus.IN_PROGRESS,
                resultingStatus,
                progress,
                result,
                NOW
        );
    }

    @Test
    void shouldReturnFalseWhenTaskResultWasNotUpdated() {
        when(repository.updateResult(
                anyLong(),
                any(UUID.class),
                any(TaskStatus.class),
                any(TaskStatus.class),
                anyInt(),
                anyString(),
                any(ZonedDateTime.class)
        )).thenReturn(0);

        boolean updated = taskService.updateTaskResult(
                1L,
                UUID.randomUUID(),
                TaskStatus.FAILED,
                50,
                "Execution failed"
        );

        assertFalse(updated);
    }

    @Test
    void shouldRescheduleTimedOutTaskWhenRetriesRemain() {
        Task task = createTask();
        task.setStatus(TaskStatus.IN_PROGRESS);
        task.setAttempt(1);
        task.setProgress(50);
        task.setStartedAt(NOW.minusSeconds(60));
        task.setAttemptId(UUID.randomUUID());
        task.setLeaseUntil(NOW.minusSeconds(10));
        task.setFinishedAt(NOW.minusSeconds(60));

        when(repository.findTimedOut(NOW, TIMEOUT_BATCH_SIZE))
                .thenReturn(List.of(task));

        taskService.rescheduleTimedOutTasks();

        assertEquals(TaskStatus.NEW, task.getStatus());
        assertEquals(0, task.getProgress());
        assertEquals(NOW.plus(ATTEMPT_DELAY_MS, ChronoUnit.MILLIS), task.getNextAttemptAt());
        assertNull(task.getStartedAt());
        assertNull(task.getAttemptId());
        assertNull(task.getLeaseUntil());
        assertNull(task.getFinishedAt());

        verify(repository).findTimedOut(NOW, TIMEOUT_BATCH_SIZE);
    }

    @Test
    void shouldFailTimedOutTaskWhenMaximumRetriesExceeded() {
        Task task = createTask();
        task.setStatus(TaskStatus.IN_PROGRESS);
        task.setAttempt(MAX_RETRY_ATTEMPTS);
        task.setProgress(50);
        task.setAttemptId(UUID.randomUUID());
        task.setLeaseUntil(NOW.minusSeconds(10));

        taskServiceFindTimedOut(task);

        assertEquals(TaskStatus.FAILED, task.getStatus());
        assertEquals("Maximum amount of retries exceeded", task.getResultDescription());
        assertNull(task.getAttemptId());
        assertNull(task.getLeaseUntil());
        assertNull(task.getFinishedAt());
    }

    @Test
    void shouldRescheduleMultipleTimedOutTasksIndependently() {
        Task taskWithRetriesRemaining = createTask();
        taskWithRetriesRemaining.setAttempt(1);
        taskWithRetriesRemaining.setStatus(TaskStatus.IN_PROGRESS);
        taskWithRetriesRemaining.setAttemptId(UUID.randomUUID());
        taskWithRetriesRemaining.setLeaseUntil(NOW.minusSeconds(10));

        Task taskWithRetriesExhausted = createTask();
        taskWithRetriesExhausted.setAttempt(MAX_RETRY_ATTEMPTS);
        taskWithRetriesExhausted.setStatus(TaskStatus.IN_PROGRESS);
        taskWithRetriesExhausted.setAttemptId(UUID.randomUUID());
        taskWithRetriesExhausted.setLeaseUntil(NOW.minusSeconds(10));

        when(repository.findTimedOut(NOW, TIMEOUT_BATCH_SIZE))
                .thenReturn(List.of(taskWithRetriesRemaining, taskWithRetriesExhausted));

        taskService.rescheduleTimedOutTasks();

        assertEquals(TaskStatus.NEW, taskWithRetriesRemaining.getStatus());
        assertEquals(TaskStatus.FAILED, taskWithRetriesExhausted.getStatus());

        assertNull(taskWithRetriesRemaining.getAttemptId());
        assertNull(taskWithRetriesExhausted.getAttemptId());
    }

    @Test
    void shouldDoNothingWhenNoTimedOutTasksExist() {
        when(repository.findTimedOut(NOW, TIMEOUT_BATCH_SIZE))
                .thenReturn(List.of());

        assertDoesNotThrow(taskService::rescheduleTimedOutTasks);

        verify(repository).findTimedOut(NOW, TIMEOUT_BATCH_SIZE);
    }

    private void taskServiceFindTimedOut(Task task) {
        when(repository.findTimedOut(NOW, TIMEOUT_BATCH_SIZE))
                .thenReturn(List.of(task));

        taskService.rescheduleTimedOutTasks();
    }

    @Test
    void shouldRescheduleFailedTaskBackToNew() {
        Long taskId = 5L;
        UUID messageId = UUID.randomUUID();

        Task task = new Task();
        task.setId(taskId);
        task.setMessageId(messageId);
        task.setName("test-task - reschedule");
        task.setWorkloadTime(Duration.ofSeconds(10));
        task.setStatus(TaskStatus.FAILED);
        task.setAttempt(2);
        task.setProgress(75);
        task.setStartedAt(NOW.minusMinutes(10));
        task.setFinishedAt(NOW.minusMinutes(5));
        task.setNextAttemptAt(NOW.minusSeconds(60));
        task.setLeaseUntil(NOW.minusMinutes(10));
        task.setAttemptId(UUID.randomUUID());
        task.setResultDescription("Execution failed: connection timeout");

        when(repository.findByIdAndStatus(taskId, TaskStatus.FAILED))
                .thenReturn(Optional.of(task));

        taskService.rescheduleFailedTask(taskId);

        assertEquals(TaskStatus.NEW, task.getStatus());
        assertEquals(0, task.getProgress());
        assertNull(task.getStartedAt());
        assertNull(task.getFinishedAt());
        assertEquals(NOW.plus(ATTEMPT_DELAY_MS, ChronoUnit.MILLIS), task.getNextAttemptAt());
        assertNull(task.getLeaseUntil());
        assertNull(task.getAttemptId());
        assertNull(task.getResultDescription());

        verify(repository).findByIdAndStatus(taskId, TaskStatus.FAILED);
    }

    @Test
    void shouldThrowTaskNotRescheduledWhenMaxRetriesExceeded() {
        Long taskId = 6L;

        Task task = new Task();
        task.setId(taskId);
        task.setStatus(TaskStatus.FAILED);
        task.setAttempt(MAX_RETRY_ATTEMPTS);
        task.setProgress(50);
        task.setResultDescription("Maximum amount of retries exceeded");

        when(repository.findByIdAndStatus(taskId, TaskStatus.FAILED))
                .thenReturn(Optional.of(task));

        TaskNotRescheduledException ex = assertThrows(
                TaskNotRescheduledException.class,
                () -> taskService.rescheduleFailedTask(taskId)
        );

        assertTrue(ex.getMessage().contains("maximum amount of retries exceeded"));
        assertTrue(ex.getMessage().contains(String.valueOf(taskId)));

        assertEquals(TaskStatus.FAILED, task.getStatus());
        assertEquals(MAX_RETRY_ATTEMPTS, task.getAttempt());
        assertEquals(50, task.getProgress());

        verify(repository).findByIdAndStatus(taskId, TaskStatus.FAILED);
        verify(repository, never()).save(any());
    }

    @Test
    void shouldThrowTaskNotFoundExceptionWhenTaskDoesNotExist() {
        Long nonExistentId = 999L;

        when(repository.findByIdAndStatus(nonExistentId, TaskStatus.FAILED))
                .thenReturn(Optional.empty());

        TaskNotFoundException ex = assertThrows(
                TaskNotFoundException.class,
                () -> taskService.rescheduleFailedTask(nonExistentId)
        );

        assertTrue(ex.getMessage().contains("Failed task not found"));
        assertTrue(ex.getMessage().contains(String.valueOf(nonExistentId)));

        verify(repository).findByIdAndStatus(nonExistentId, TaskStatus.FAILED);
        verify(repository, never()).save(any());
    }

    private Task createTask() {
        Task task = new Task();
        task.setId(1L);
        task.setMessageId(UUID.randomUUID());
        task.setName("test-task");
        task.setWorkloadTime(Duration.ofSeconds(10));
        task.setStatus(TaskStatus.NEW);
        task.setAttempt(0);
        task.setProgress(0);
        task.setNextAttemptAt(NOW);
        return task;
    }
}