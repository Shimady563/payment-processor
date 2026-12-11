package com.shimady.payment.processor.domain.task.exception;

public class TaskNotRescheduledException extends RuntimeException {
    public TaskNotRescheduledException(String message) {
        super(message);
    }
}
