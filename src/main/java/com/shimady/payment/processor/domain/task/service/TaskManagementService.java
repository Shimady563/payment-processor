package com.shimady.payment.processor.domain.task.service;

import com.shimady.payment.processor.domain.task.execution.model.TaskExecution;
import com.shimady.payment.processor.domain.task.model.TaskStatus;
import com.shimady.payment.processor.integration.task.model.CreateTaskRequest;

import java.util.Optional;
import java.util.UUID;

public interface TaskManagementService {

    void createTask(CreateTaskRequest request);

    Optional<TaskExecution> getReadyTask();

    boolean updateTaskProgress(Long id, UUID attemptId, int progress);

    boolean updateTaskResult(Long id, UUID attemptId, TaskStatus status, int progress, String result);

    void rescheduleTimedOutTasks();

    void rescheduleFailedTask(Long id);
}
