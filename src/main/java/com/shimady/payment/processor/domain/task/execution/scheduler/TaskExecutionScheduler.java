package com.shimady.payment.processor.domain.task.execution.scheduler;

import com.shimady.payment.processor.domain.task.execution.config.properties.TaskExecutionProperties;
import com.shimady.payment.processor.domain.task.execution.model.TaskExecution;
import com.shimady.payment.processor.domain.task.execution.service.TaskExecutionService;
import com.shimady.payment.processor.domain.task.service.TaskManagementService;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(value = "task.execution.enabled", havingValue = "true")
public class TaskExecutionScheduler {
    private final AtomicBoolean stopping = new AtomicBoolean(false);
    private final TaskManagementService taskService;
    private final TaskExecutionService taskExecutionService;
    private final TaskExecutionProperties properties;

    @Qualifier("taskExecutionExecutor")
    private final ThreadPoolExecutor executor;

    @Scheduled(fixedDelayString = "${task.execution.scheduleDelayMs}")
    public void executeTask() {
        if (stopping.get() || executor.isShutdown()) {
            log.debug("Execution skipped, because executer is shutting down");
            return;
        }
        for (int i = 0; i < executor.getMaximumPoolSize(); i++) {
            try {
                executor.execute(this::runTask);
            } catch (RejectedExecutionException e) {
                break;
            }
        }
    }

    private void runTask() {
        try {
            while (!stopping.get() && !Thread.currentThread().isInterrupted()) {
                Optional<TaskExecution> taskExecutionOpt = taskService.getReadyTask();
                if (taskExecutionOpt.isEmpty()) {
                    return;
                }
                taskExecutionService.executeTask(taskExecutionOpt.get());
            }
        } catch (Exception e) {
            log.error("Task execution loop failed with error: ", e);
        }
    }

    @PreDestroy
    public void shutdown() {
        stopping.set(true);
        executor.shutdown();
        try {
            if (!executor.awaitTermination(properties.getWaitForShutdownMs(), TimeUnit.MILLISECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            log.error("Error while shutting down executor: ", e);
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
