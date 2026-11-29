
package com.shimady.payment.processor.integration.task.mapper;

import com.shimady.payment.processor.integration.task.dto.TaskRequestDto;
import com.shimady.payment.processor.integration.task.model.CreateTaskRequest;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import java.time.Duration;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TaskRequestMapperTest {
    private final TaskRequestMapper mapper = Mappers.getMapper(TaskRequestMapper.class);

    @Test
    void shouldMapToCreateTaskRequest() {
        var messageId = UUID.randomUUID();
        var name = "Create payment";
        var workloadTime = Duration.ofMinutes(5);

        var dto = new TaskRequestDto(
                messageId,
                name,
                workloadTime
        );

        var expected = new CreateTaskRequest(
                messageId,
                name,
                workloadTime
        );

        var result = mapper.map(dto);

        assertEquals(expected, result);
    }
}
