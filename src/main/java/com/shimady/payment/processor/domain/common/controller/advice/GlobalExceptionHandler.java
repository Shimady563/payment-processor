package com.shimady.payment.processor.domain.common.controller.advice;

import com.shimady.payment.processor.domain.common.controller.dto.AppError;
import com.shimady.payment.processor.domain.common.controller.dto.ValidationError;
import com.shimady.payment.processor.domain.common.controller.mapper.ViolationMapper;
import com.shimady.payment.processor.domain.task.exception.TaskNotFoundException;
import com.shimady.payment.processor.domain.task.exception.TaskNotRescheduledException;
import com.shimady.payment.processor.domain.task.exception.TaskSearchBadRequestException;
import jakarta.validation.ConstraintViolationException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.List;


@Slf4j
@RestControllerAdvice
@RequiredArgsConstructor
public class GlobalExceptionHandler {
    private final ViolationMapper violationMapper;

    @ExceptionHandler(TaskNotFoundException.class)
    public ResponseEntity<AppError> handleTaskNotFoundException(TaskNotFoundException ex) {
        log.error("Task not found: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(AppError.of(HttpStatus.NOT_FOUND.value(), ex.getMessage()));
    }

    @ExceptionHandler(TaskNotRescheduledException.class)
    public ResponseEntity<AppError> handleTaskNotRescheduledException(TaskNotRescheduledException ex) {
        log.error("Task cannot be reschedule: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(AppError.of(HttpStatus.BAD_REQUEST.value(), ex.getMessage()));
    }

    @ExceptionHandler(TaskSearchBadRequestException.class)
    public ResponseEntity<AppError> handleTaskSearchBadRequestException(TaskSearchBadRequestException ex) {
        log.error("Task search bad request: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(AppError.of(HttpStatus.BAD_REQUEST.value(), ex.getMessage()));
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ValidationError> handleConstraintViolationException(ConstraintViolationException ex) {
        log.error("Constraint validation error: {}", ex.getMessage());
        List<ValidationError.Violation> violations = ex.getConstraintViolations().stream()
                .map(violationMapper::mapConstraintViolation)
                .toList();
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ValidationError.of(violations, HttpStatus.BAD_REQUEST.value()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ValidationError> handleMethodArgumentNotValidException(MethodArgumentNotValidException ex) {
        log.error("Method argument not valid: {}", ex.getMessage());
        List<ValidationError.Violation> violations = ex.getBindingResult().getFieldErrors().stream()
                .map(violationMapper::mapFieldError)
                .toList();
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ValidationError.of(violations, HttpStatus.BAD_REQUEST.value()));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<AppError> handleMethodArgumentTypeMismatchException(
            MethodArgumentTypeMismatchException ex
    ) {
        log.error("Method argument type mismatch: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(AppError.of(HttpStatus.BAD_REQUEST.value(), ex.getMessage()));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<AppError> handleAccessDeniedException(AccessDeniedException ex) {
        log.error("Access denied: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(AppError.of(HttpStatus.FORBIDDEN.value(), ex.getMessage()));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<AppError> handleGenericException(Exception ex) {
        log.error("Unexpected error occurred:", ex);
        if (ex instanceof ErrorResponse err) {
            return handleErrorResponse(err);
        }
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(AppError.of(HttpStatus.INTERNAL_SERVER_ERROR.value(), "Internal server error"));
    }

    private ResponseEntity<AppError> handleErrorResponse(ErrorResponse err) {
        HttpStatusCode status = err.getStatusCode();
        String message = status.is4xxClientError() ? "Invalid request" : "Internal server error";
        return ResponseEntity.status(status)
                .headers(err.getHeaders())
                .body(AppError.of(status.value(), message));
    }
}
