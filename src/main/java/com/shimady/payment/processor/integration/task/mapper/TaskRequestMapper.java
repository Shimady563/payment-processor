package com.shimady.payment.processor.integration.task.mapper;

import com.shimady.payment.processor.config.CommonMapperConfig;
import com.shimady.payment.processor.integration.task.dto.TaskRequestDto;
import com.shimady.payment.processor.integration.task.model.CreateTaskRequest;
import org.mapstruct.Mapper;

@Mapper(config = CommonMapperConfig.class)
public interface TaskRequestMapper {

    CreateTaskRequest map(TaskRequestDto dto);
}
