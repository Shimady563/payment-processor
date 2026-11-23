package com.shimady.kafka.common.consumer;

public class DifferentMessageIdException extends RuntimeException {
    public DifferentMessageIdException(String message) {
        super(message);
    }
}
