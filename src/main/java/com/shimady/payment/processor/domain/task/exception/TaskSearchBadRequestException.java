package com.shimady.payment.processor.domain.task.exception;

public class TaskSearchBadRequestException extends RuntimeException {
    public TaskSearchBadRequestException(String message) {
        super(message);
    }
}
