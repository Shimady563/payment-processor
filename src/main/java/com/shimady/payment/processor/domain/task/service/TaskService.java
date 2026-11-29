package com.shimady.payment.processor.domain.task.service;

import com.shimady.payment.processor.domain.task.model.Task;
import com.shimady.payment.processor.domain.task.model.TaskStatus;
import com.shimady.payment.processor.domain.task.repository.TaskRepository;
import com.shimady.payment.processor.integration.task.model.CreateTaskRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.ZonedDateTime;

@Slf4j
@Service
@RequiredArgsConstructor
public class TaskService {
    private final TaskRepository repository;
    private final Clock clock;

    public void createTask(CreateTaskRequest request) {
        log.debug("Creating new task. Id: [{}]", request.messageId());
        Task task = new Task();
        task.setMessageId(request.messageId());
        task.setName(request.name());
        task.setWorkloadTime(request.workloadTime());
        task.setStatus(TaskStatus.NEW);
        task.setAttempt(0);
        task.setNextAttemptAt(ZonedDateTime.now(clock).plusSeconds(5L));
        repository.save(task);
    }
}
