package com.shimady.payment.processor.domain.task.query.service;


import com.shimady.payment.processor.domain.task.controller.dto.TaskDto;

import java.util.UUID;

public interface TaskQueryService {

    TaskDto getTask(Long id, UUID messageId);
}
