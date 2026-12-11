package com.shimady.payment.processor.domain.task.controller.mapper;

import com.shimady.payment.processor.config.CommonMapperConfig;
import com.shimady.payment.processor.domain.task.controller.dto.TaskDto;
import com.shimady.payment.processor.domain.task.model.Task;
import org.mapstruct.Mapper;

@Mapper(config = CommonMapperConfig.class)
public interface TaskApiDtoMapper {

    TaskDto map(Task task);
}
