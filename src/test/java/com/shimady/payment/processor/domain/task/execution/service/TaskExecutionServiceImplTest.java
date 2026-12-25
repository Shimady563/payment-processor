package com.shimady.payment.processor.domain.task.execution.service;

import com.shimady.payment.processor.domain.task.execution.config.properties.TaskExecutionProperties;
import com.shimady.payment.processor.domain.task.execution.metrics.TaskExecutionMetricsService;
import com.shimady.payment.processor.domain.task.execution.model.TaskExecution;
import com.shimady.payment.processor.domain.task.service.TaskManagementService;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TaskExecutionServiceImplTest {

    @Test
    void shouldRenewNearExpiryLeaseBeforeSleeping() throws Exception {
        TaskManagementService taskService = mock(TaskManagementService.class);
        TaskWorkload workload = mock(TaskWorkload.class);
        TaskExecutionMetricsService metrics = mock(TaskExecutionMetricsService.class);
        Clock clock = Clock.fixed(Instant.parse("2026-12-22T10:00:00Z"), ZoneOffset.UTC);
        TaskExecutionProperties properties = new TaskExecutionProperties();
        properties.setLeaseForSec(1);
        when(taskService.updateTaskProgress(anyLong(), any(UUID.class), anyInt())).thenReturn(true);
        when(taskService.updateTaskResult(anyLong(), any(UUID.class), any(), anyInt(), any())).thenReturn(true);

        TaskExecutionServiceImpl service = new TaskExecutionServiceImpl(
                taskService, workload, metrics, clock, properties);
        TaskExecution execution = new TaskExecution(
                UUID.randomUUID(), 1L, UUID.randomUUID(), Duration.ofMillis(100),
                ZonedDateTime.now(clock).plus(10, ChronoUnit.MILLIS));

        service.executeTask(execution);

        verify(taskService).updateTaskProgress(execution.taskId(), execution.id(), 0);
        verify(workload).execute(100);
    }
}
