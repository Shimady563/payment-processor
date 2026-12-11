package com.shimady.payment.processor.domain.task.execution.service;

import com.shimady.payment.processor.domain.task.execution.model.TaskExecution;

public interface TaskExecutionService {

    void executeTask(TaskExecution execution);
}
