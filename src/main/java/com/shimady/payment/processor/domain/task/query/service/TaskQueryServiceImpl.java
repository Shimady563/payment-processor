package com.shimady.payment.processor.domain.task.query.service;

import com.shimady.payment.processor.domain.task.controller.dto.TaskDto;
import com.shimady.payment.processor.domain.task.controller.mapper.TaskApiDtoMapper;
import com.shimady.payment.processor.domain.task.exception.TaskNotFoundException;
import com.shimady.payment.processor.domain.task.exception.TaskSearchBadRequestException;
import com.shimady.payment.processor.domain.task.model.Task;
import com.shimady.payment.processor.domain.task.repository.TaskRepository;
import com.shimady.payment.processor.domain.task.repository.TaskSpecification;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TaskQueryServiceImpl implements TaskQueryService {
    private final TaskRepository repository;
    private final TaskApiDtoMapper mapper;

    @Override
    public TaskDto getTask(Long id, UUID messageId) {
        log.debug("Finding task with id: {}, messageId: {}", id, messageId);

        if (id == null && messageId == null) {
            throw new TaskSearchBadRequestException("At least one of task ID or message ID must be provided");
        }

        Specification<Task> spec = TaskSpecification.getForIdAndMessageId(id, messageId);
        return repository.findOne(spec)
                .map(mapper::map)
                .orElseThrow(() -> new TaskNotFoundException("Task not found by id: " + id
                        + " and/or message id: " + messageId));
    }
}
