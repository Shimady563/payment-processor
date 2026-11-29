package com.shimady.kafka.common.serialization;

import tools.jackson.core.JacksonException;

public class SerializationException extends RuntimeException {
    public SerializationException(JacksonException message) {
        super(message);
    }
}
