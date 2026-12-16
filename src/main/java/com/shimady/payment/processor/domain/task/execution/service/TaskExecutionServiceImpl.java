package com.shimady.payment.processor.domain.task.execution.service;

import com.shimady.payment.processor.domain.task.execution.metrics.TaskExecutionMetricsService;
import com.shimady.payment.processor.domain.task.execution.model.TaskExecution;
import com.shimady.payment.processor.domain.task.model.TaskStatus;
import com.shimady.payment.processor.domain.task.service.TaskManagementService;
import io.micrometer.core.annotation.Timed;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class TaskExecutionServiceImpl implements TaskExecutionService {
    private final TaskManagementService taskService;
    private final TaskWorkload taskWorkload;
    private final TaskExecutionMetricsService metricsService;

    @Timed("task.execution")
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public void executeTask(TaskExecution execution) {
        log.debug("Executing task with id: [{}]. Execution id: [{}]", execution.taskId(), execution.id());
        long elapsed = 0;
        int progress = 0;
        long duration = execution.workloadTime().toMillis();

        try {
            while (elapsed < duration) {
                long step = Math.min(1000L, duration - elapsed);
                taskWorkload.execute(step);
                elapsed += step;
                progress = Math.min(99, (int) ((double) elapsed / duration * 100));
                if (elapsed < duration &&
                        !taskService.updateTaskProgress(execution.taskId(), execution.id(), progress)) {
                    log.warn("Attempt with id: [{}] and task id: [{}] couldn't update progress",
                            execution.id(), execution.taskId());
                    metricsService.recordStateUpdateFailed();
                    return;
                }
            }
            saveResult(execution, TaskStatus.COMPLETED, 100, "Success");
        } catch (InterruptedException e) {
            log.error("Task execution with id: [{}] was interrupted: ", execution.id(), e);
            metricsService.recordFailedWithFatalError();
            try {
                saveResult(execution, TaskStatus.FAILED, progress, "Execution interrupted");
            } finally {
                Thread.currentThread().interrupt();
            }
        } catch (DataAccessException e) {
            log.error("Could not update progress in execution with id: [{}]:", execution.id(), e);
            metricsService.recordStateUpdateFailed();
        } catch (Exception e) {
            log.error("Task execution with id: [{}] failed: ", execution.id(), e);
            metricsService.recordFailedWithFatalError();
        }
    }

    private void saveResult(TaskExecution execution, TaskStatus status, int progress, String result) {
        try {
            boolean updated =
                    taskService.updateTaskResult(execution.taskId(), execution.id(), status, progress, result);
            if (!updated) {
                log.warn("Could not save result of task execution with id: [{}]", execution.id());
                metricsService.recordStateUpdateFailed();
            } else if (status == TaskStatus.COMPLETED) {
                metricsService.recordSuccessfullyCompleted();
            } else if (status == TaskStatus.FAILED) {
                metricsService.recordFailedStateUpdated();
            }
        } catch (Exception e) {
            log.error("Error while saving result of task execution with id: [{}]:", execution.id(), e);
            metricsService.recordStateUpdateFailed();
        }
    }
}
