package com.shimady.payment.processor.domain.task.controller.mapper;

import com.shimady.payment.processor.domain.task.controller.dto.TaskDto;
import com.shimady.payment.processor.domain.task.model.Task;
import com.shimady.payment.processor.domain.task.model.TaskStatus;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import java.time.Duration;
import java.time.ZonedDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TaskApiDtoMapperTest {

    private static final ZonedDateTime NOW =
            ZonedDateTime.parse("2026-12-09T10:00:00Z");

    private final TaskApiDtoMapper mapper = Mappers.getMapper(TaskApiDtoMapper.class);

    @Test
    void shouldMapToTaskDto() {
        Task task = new Task();
        task.setId(3L);
        task.setMessageId(UUID.randomUUID());
        task.setName("Process payment for order 1003");
        task.setStatus(TaskStatus.COMPLETED);
        task.setWorkloadTime(Duration.ofMinutes(7));
        task.setCreatedAt(NOW.minusHours(2));
        task.setNextAttemptAt(NOW.minusHours(2).plusSeconds(5));
        task.setStartedAt(NOW.minusMinutes(5));
        task.setFinishedAt(NOW);
        task.setLeaseUntil(NOW.plusMinutes(1));
        task.setAttemptId(UUID.randomUUID());
        task.setAttempt(1);
        task.setProgress(100);
        task.setResultDescription(
                "Payment processed successfully. Transaction ID: TXN-98765"
        );
        task.setOptimisticLockingVersion(2);

        TaskDto result = mapper.map(task);

        assertEquals(task.getId(), result.id());
        assertEquals(task.getMessageId(), result.messageId());
        assertEquals(task.getName(), result.name());
        assertEquals(task.getStatus(), result.status());
        assertEquals(task.getWorkloadTime(), result.workloadTime());
        assertEquals(task.getCreatedAt(), result.createdAt());
        assertEquals(task.getNextAttemptAt(), result.nextAttemptAt());
        assertEquals(task.getStartedAt(), result.startedAt());
        assertEquals(task.getFinishedAt(), result.finishedAt());
        assertEquals(task.getAttempt(), result.attempt());
        assertEquals(task.getProgress(), result.progress());
        assertEquals(task.getResultDescription(), result.resultDescription());
    }
}