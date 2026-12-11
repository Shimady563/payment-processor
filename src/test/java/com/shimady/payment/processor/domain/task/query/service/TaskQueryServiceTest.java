
package com.shimady.payment.processor.domain.task.query.service;

import com.shimady.payment.processor.domain.task.controller.dto.TaskDto;
import com.shimady.payment.processor.domain.task.controller.mapper.TaskApiDtoMapper;
import com.shimady.payment.processor.domain.task.exception.TaskNotFoundException;
import com.shimady.payment.processor.domain.task.exception.TaskSearchBadRequestException;
import com.shimady.payment.processor.domain.task.model.Task;
import com.shimady.payment.processor.domain.task.model.TaskStatus;
import com.shimady.payment.processor.domain.task.repository.TaskRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.jpa.domain.Specification;

import java.time.Duration;
import java.time.ZonedDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TaskQueryServiceTest {

    private static final ZonedDateTime NOW =
            ZonedDateTime.parse("2026-12-09T10:00:00Z");

    @Mock
    private TaskRepository repository;

    private final TaskApiDtoMapper mapper =
            Mappers.getMapper(TaskApiDtoMapper.class);

    private TaskQueryService queryService;

    @BeforeEach
    void setUp() {
        queryService = new TaskQueryServiceImpl(repository, mapper);
    }

    @Test
    void shouldGetTaskById() {
        Task task = createTask();
        Long taskId = task.getId();

        when(repository.findOne(any(Specification.class)))
                .thenReturn(Optional.of(task));

        TaskDto result = queryService.getTask(taskId, null);

        assertNotNull(result);
        assertEquals(taskId, result.id());
        assertEquals(task.getMessageId(), result.messageId());
        assertEquals(task.getName(), result.name());
        assertEquals(task.getStatus(), result.status());
        assertEquals(task.getWorkloadTime(), result.workloadTime());
        assertEquals(task.getCreatedAt(), result.createdAt());
        assertEquals(task.getNextAttemptAt(), result.nextAttemptAt());

        verify(repository).findOne(any(Specification.class));
    }

    @Test
    void shouldGetTaskByMessageId() {
        Task task = createTask();
        UUID messageId = task.getMessageId();

        when(repository.findOne(any(Specification.class)))
                .thenReturn(Optional.of(task));

        TaskDto result = queryService.getTask(null, messageId);

        assertNotNull(result);
        assertEquals(messageId, result.messageId());
        assertEquals(task.getId(), result.id());
        assertEquals(task.getName(), result.name());
        assertEquals(task.getStatus(), result.status());

        verify(repository).findOne(any(Specification.class));
    }

    @Test
    void shouldGetTaskMatchingBothIdAndMessageId() {
        Task task = createTask();

        when(repository.findOne(any(Specification.class)))
                .thenReturn(Optional.of(task));

        TaskDto result = queryService.getTask(
                task.getId(),
                task.getMessageId()
        );

        assertNotNull(result);
        assertEquals(task.getId(), result.id());
        assertEquals(task.getMessageId(), result.messageId());

        verify(repository).findOne(any(Specification.class));
    }

    @Test
    void shouldThrowWhenBothParamsAreNull() {
        assertThrows(
                TaskSearchBadRequestException.class,
                () -> queryService.getTask(null, null)
        );

        verifyNoInteractions(repository);
    }

    @Test
    void shouldThrowTaskNotFoundWhenIdDoesNotExist() {
        when(repository.findOne(any(Specification.class)))
                .thenReturn(Optional.empty());

        assertThrows(
                TaskNotFoundException.class,
                () -> queryService.getTask(999L, null)
        );

        verify(repository).findOne(any(Specification.class));
    }

    @Test
    void shouldThrowTaskNotFoundWhenMessageIdDoesNotExist() {
        UUID messageId = UUID.randomUUID();

        when(repository.findOne(any(Specification.class)))
                .thenReturn(Optional.empty());

        assertThrows(
                TaskNotFoundException.class,
                () -> queryService.getTask(null, messageId)
        );

        verify(repository).findOne(any(Specification.class));
    }

    @Test
    void shouldThrowTaskNotFoundWhenNoMatchForBothParams() {
        Long taskId = 1L;
        UUID messageId = UUID.randomUUID();

        when(repository.findOne(any(Specification.class)))
                .thenReturn(Optional.empty());

        TaskNotFoundException exception = assertThrows(
                TaskNotFoundException.class,
                () -> queryService.getTask(taskId, messageId)
        );

        assertTrue(exception.getMessage().contains("Task not found"));
        assertTrue(exception.getMessage().contains(taskId.toString()));
        assertTrue(exception.getMessage().contains(messageId.toString()));

        verify(repository).findOne(any(Specification.class));
    }

    private Task createTask() {
        Task task = new Task();
        task.setId(1L);
        task.setMessageId(UUID.randomUUID());
        task.setName("Process payment for order 1001");
        task.setStatus(TaskStatus.NEW);
        task.setWorkloadTime(Duration.ofSeconds(300));
        task.setCreatedAt(NOW);
        task.setNextAttemptAt(NOW.plusSeconds(5));
        task.setAttempt(0);
        task.setProgress(0);
        task.setOptimisticLockingVersion(0);

        return task;
    }
}
