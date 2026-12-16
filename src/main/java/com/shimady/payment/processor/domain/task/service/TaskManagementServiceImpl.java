package com.shimady.payment.processor.domain.task.service;

import com.shimady.payment.processor.domain.task.exception.TaskNotFoundException;
import com.shimady.payment.processor.domain.task.exception.TaskNotRescheduledException;
import com.shimady.payment.processor.domain.task.execution.config.properties.TaskExecutionProperties;
import com.shimady.payment.processor.domain.task.execution.model.TaskExecution;
import com.shimady.payment.processor.domain.task.model.Task;
import com.shimady.payment.processor.domain.task.model.TaskStatus;
import com.shimady.payment.processor.domain.task.repository.TaskRepository;
import com.shimady.payment.processor.integration.task.model.CreateTaskRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class TaskManagementServiceImpl implements TaskManagementService {
    private final TaskRepository repository;
    private final Clock clock;
    private final TaskExecutionProperties properties;

    public void createTask(CreateTaskRequest request) {
        log.debug("Creating new task. MessageId: [{}]", request.messageId());
        Task task = new Task();
        task.setMessageId(request.messageId());
        task.setName(request.name());
        task.setWorkloadTime(request.workloadTime());
        task.setStatus(TaskStatus.NEW);
        task.setAttempt(0);
        task.setProgress(0);
        task.setNextAttemptAt(ZonedDateTime.now(clock).plus(properties.getAttemptDelayMs(), ChronoUnit.MILLIS));
        repository.save(task);
    }

    @Override
    @Retryable(
            includes = OptimisticLockingFailureException.class,
            maxRetriesString = "${task.execution.methodRetry.maxRetries}",
            delayString = "${task.execution.methodRetry.delay}",
            multiplierString = "${task.execution.methodRetry.multiplier}",
            jitterString = "${task.execution.methodRetry.jitter}")
    public Optional<TaskExecution> getReadyTask() {
        ZonedDateTime now = ZonedDateTime.now(clock);
        Optional<Task> taskOpt = repository.findReadyForProcessing(now);
        taskOpt.ifPresent(task -> {
            log.debug("Found task ready for processing. Task id: [{}]", task.getId());
            task.setStartedAt(now);
            task.setAttempt(task.getAttempt() + 1);
            task.setStatus(TaskStatus.IN_PROGRESS);
            task.setAttemptId(UUID.randomUUID());
            task.setNextAttemptAt(now.plus(properties.getAttemptDelayMs(), ChronoUnit.MILLIS));
            task.setLeaseUntil(now.plusSeconds(properties.getLeaseForSec()));
            repository.saveAndFlush(task);
        });
        return taskOpt.map(t -> new TaskExecution(
                t.getAttemptId(),
                t.getId(),
                t.getMessageId(),
                t.getWorkloadTime()
        ));
    }

    @Override
    public boolean updateTaskProgress(Long id, UUID attemptId, int progress) {
        log.debug("Updating task with id: [{}]. Attempt id: [{}], progress: [{}]", id, attemptId, progress);
        ZonedDateTime now = ZonedDateTime.now(clock);
        return repository.updateProgress(
                id,
                attemptId,
                TaskStatus.IN_PROGRESS,
                progress,
                now.plusSeconds(properties.getLeaseForSec()),
                now
        ) == 1;
    }

    @Override
    public boolean updateTaskResult(Long id, UUID attemptId, TaskStatus status, int progress, String result) {
        log.debug("Updating task with id: [{}]. Attempt id: [{}], status: [{}], progress: [{}], result: [{}]",
                id, attemptId, status, progress, result);
        return repository.updateResult(
                id,
                attemptId,
                TaskStatus.IN_PROGRESS,
                status,
                progress,
                result,
                ZonedDateTime.now(clock)
        ) == 1;
    }

    @Override
    public void rescheduleTimedOutTasks() {
        ZonedDateTime now = ZonedDateTime.now(clock);
        List<Task> timedOut = repository.findTimedOut(now, properties.getTimeout().getBatchSize());
        if (!timedOut.isEmpty()) {
            log.debug("Found {} timed out tasks, rescheduling", timedOut.size());
            for (Task task : timedOut) {
                if (task.getAttempt() >= properties.getMaxRetryAttempts()) {
                    task.setStatus(TaskStatus.FAILED);
                    task.setResultDescription("Maximum amount of retries exceeded");
                } else {
                    task.setStatus(TaskStatus.NEW);
                    task.setNextAttemptAt(now.plus(properties.getAttemptDelayMs(), ChronoUnit.MILLIS));
                    task.setProgress(0);
                    task.setStartedAt(null);
                }
                task.setAttemptId(null);
                task.setLeaseUntil(null);
                task.setFinishedAt(null);
            }
        }
    }

    @Override
    public void rescheduleFailedTask(Long id) {
        log.debug("Rescheduling failed task by id: {}", id);
        Task task = repository.findByIdAndStatus(id, TaskStatus.FAILED)
                .orElseThrow(() -> new TaskNotFoundException("Failed task not found with id: " + id));

        if (task.getAttempt() >= properties.getMaxRetryAttempts()) {
            throw new TaskNotRescheduledException("Cannot reschedule failed task with id: " + id
                    + " because maximum amount of retries exceeded");
        }

        ZonedDateTime now = ZonedDateTime.now(clock);
        task.setStatus(TaskStatus.NEW);
        task.setNextAttemptAt(now.plus(properties.getAttemptDelayMs(), ChronoUnit.MILLIS));
        task.setProgress(0);
        task.setStartedAt(null);
        task.setFinishedAt(null);
        task.setLeaseUntil(null);
        task.setAttemptId(null);
        task.setResultDescription(null);
    }
}
