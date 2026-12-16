package com.shimady.payment.processor.domain.task.controller;

import com.shimady.payment.processor.config.SwaggerConfig;
import com.shimady.payment.processor.domain.common.controller.dto.AppError;
import com.shimady.payment.processor.domain.common.controller.dto.ValidationError;
import com.shimady.payment.processor.domain.task.controller.dto.TaskDto;
import com.shimady.payment.processor.domain.task.query.service.TaskQueryService;
import com.shimady.payment.processor.domain.task.service.TaskManagementService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

import static com.shimady.payment.processor.config.SwaggerConfig.JWT;


@RestController
@RequestMapping("/tasks")
@RequiredArgsConstructor
@Validated
@Tag(name = SwaggerConfig.Tags.TASK, description = "Task operations")
@SecurityRequirement(name = JWT)
@ApiResponse(
        responseCode = "401",
        description = "Missing, expired, or invalid bearer token",
        content = @Content(schema = @Schema(implementation = AppError.class))
)
@ApiResponse(
        responseCode = "403",
        description = "Access denied",
        content = @Content(schema = @Schema(implementation = AppError.class))
)
@ApiResponse(
        responseCode = "404",
        description = "Task not found",
        content = @Content(schema = @Schema(implementation = AppError.class))
)
public class TaskController {
    private final TaskQueryService taskQueryService;
    private final TaskManagementService taskManagementService;

    @GetMapping
    @PreAuthorize("hasAuthority('READ_TASK_INFO')")
    @Operation(
            operationId = "getTaskByIdOrMessageId",
            summary = "Get task by MessageId or Id",
            description = "Returns task information for the given identifier. "
                    + "At least one of task Id or message Id must be provided."
    )
    @ApiResponse(
            responseCode = "200",
            description = "Task information",
            content = @Content(schema = @Schema(implementation = TaskDto.class))
    )
    @ApiResponse(
            responseCode = "400",
            description = "Missing both task Id and message Id",
            content = @Content(schema = @Schema(oneOf = {AppError.class, ValidationError.class}))
    )
    public TaskDto getTaskByIdOrMessageId(
            @Parameter(name = "id", description = "Task identifier", in = ParameterIn.QUERY)
            @RequestParam(name = "id", required = false)
            Long id,

            @Parameter(name = "messageId", description = "Message identifier", in = ParameterIn.QUERY)
            @RequestParam(name = "messageId", required = false)
            UUID messageId
    ) {
        return taskQueryService.getTask(id, messageId);
    }

    @PostMapping("/{id}/reschedule")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('RESCHEDULE_TASK')")
    @Operation(
            operationId = "rescheduleFailedTask",
            summary = "Reschedule a failed task",
            description = "Reschedules a task with FAILED status back to NEW. " +
                    "Only failed tasks can be rescheduled."
    )
    @ApiResponse(
            responseCode = "204",
            description = "Task rescheduled successfully"
    )
    @ApiResponse(
            responseCode = "400",
            description = "Task cannot be rescheduled",
            content = @Content(schema = @Schema(oneOf = {AppError.class, ValidationError.class}))
    )
    public void rescheduleFailedTask(
            @Parameter(name = "id", description = "Task identifier", in = ParameterIn.PATH, required = true)
            @PathVariable(name = "id")
            Long id
    ) {
        taskManagementService.rescheduleFailedTask(id);
    }
}
