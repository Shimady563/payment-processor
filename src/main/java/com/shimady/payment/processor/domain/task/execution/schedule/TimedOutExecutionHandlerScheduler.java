package com.shimady.payment.processor.domain.task.execution.schedule;

import com.shimady.payment.processor.domain.task.service.TaskService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class TimedOutExecutionHandlerScheduler {
    private final TaskService taskService;

    @Scheduled(fixedDelayString = "${task.execution.timeout.scheduleDelayMs}")
    @SchedulerLock(
            name = "${task.execution.timeout.lockName}",
            lockAtLeastFor = "${task.execution.timeout.lockAtLeastFor}",
            lockAtMostFor = "${task.execution.timeout.lockAtMostFor}"
    )
    public void handleTimedOutTasks() {
        try {
            taskService.rescheduleTimedOutTasks();
        } catch (OptimisticLockingFailureException e) {
            log.warn("Failed to reschedule timed out tasks due to optimistic locking conflict", e);
        }
    }
}
