
package com.shimady.payment.processor.integration.task.service;

import com.shimady.payment.processor.domain.task.service.TaskManagementService;
import com.shimady.payment.processor.integration.task.dto.TaskRequestDto;
import com.shimady.payment.processor.integration.task.mapper.TaskRequestMapper;
import com.shimady.payment.processor.integration.task.model.CreateTaskRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.util.UUID;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TaskProcessingIntegrationServiceTest {

    @Mock
    private TaskManagementService taskService;

    @Mock
    private TaskRequestMapper mapper;

    @InjectMocks
    private TaskProcessingIntegrationService service;

    @Test
    void shouldProcessTask() {
        var messageId = UUID.randomUUID();
        var taskName = "Create payment";
        var workloadTime = Duration.ofMinutes(5);

        var dto = new TaskRequestDto(
                messageId,
                taskName,
                workloadTime
        );

        var expected = new CreateTaskRequest(
                messageId,
                taskName,
                workloadTime
        );

        when(mapper.map(dto)).thenReturn(expected);

        service.process(dto);

        verify(mapper).map(dto);
        verify(taskService).createTask(expected);
    }
}
