package com.shimady.payment.processor.domain.task.execution.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Service;

@Service
public class TaskExecutionMetricsService {
    private static final String METRIC_NAME = "task.execution";

    private final Counter successfullyCompletedTasks;
    private final Counter failedTasksWithFatalError;
    private final Counter failedTasksStateUpdated;
    private final Counter tasksStateUpdateFailed;

    public TaskExecutionMetricsService(MeterRegistry meterRegistry) {
        this.successfullyCompletedTasks = buildCounter(meterRegistry, "successfully_completed",
                "Count of tasks that completed successfully");
        this.failedTasksWithFatalError = buildCounter(meterRegistry, "failed_with_fatal_error",
                "Count of tasks that failed with a fatal error during execution");
        this.failedTasksStateUpdated = buildCounter(meterRegistry, "failed_state_updated",
                "Count of tasks that failed but successfully updated state to FAILED");
        this.tasksStateUpdateFailed = buildCounter(meterRegistry, "state_update_failed",
                "Count of tasks that couldn't update state before the end");
    }

    private Counter buildCounter(MeterRegistry meterRegistry, String name, String description) {
        return Counter.builder(METRIC_NAME + "." + name)
                .description(description)
                .register(meterRegistry);
    }

    /**
     * Called when a task completes successfully and its state is updated to COMPLETED.
     */
    public void recordSuccessfullyCompleted() {
        successfullyCompletedTasks.increment();
    }

    /**
     * Called when a task execution throws an exception (interrupted, data access, or other fatal error).
     */
    public void recordFailedWithFatalError() {
        failedTasksWithFatalError.increment();
    }

    /**
     * Called when a task's state is successfully updated to FAILED (saveResult succeeded with FAILED status).
     */
    public void recordFailedStateUpdated() {
        failedTasksStateUpdated.increment();
    }

    /**
     * Called when saveResult fails to update the task state (returns false).
     */
    public void recordStateUpdateFailed() {
        tasksStateUpdateFailed.increment();
    }

}
