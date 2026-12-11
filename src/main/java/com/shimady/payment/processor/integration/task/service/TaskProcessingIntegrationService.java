package com.shimady.payment.processor.integration.task.service;

import com.shimady.kafka.common.consumer.MessageProcessingIntegrationService;
import com.shimady.payment.processor.domain.task.service.TaskManagementService;
import com.shimady.payment.processor.integration.task.dto.TaskRequestDto;
import com.shimady.payment.processor.integration.task.mapper.TaskRequestMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class TaskProcessingIntegrationService implements MessageProcessingIntegrationService<TaskRequestDto> {
    private final TaskManagementService taskService;
    private final TaskRequestMapper mapper;

    @Override
    public void process(TaskRequestDto task) {
        log.info("Processing task message. MessageId: [{}], Name: [{}]", task.getMessageId(), task.name());
        taskService.createTask(mapper.map(task));
    }
}
