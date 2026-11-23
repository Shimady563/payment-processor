package com.shimady.kafka.common.consumer;

import java.util.List;

public interface MessageProcessingIntegrationService<T> {

    void process(T object);

    default void process(List<T> records) {
        records.forEach(this::process);
    }
}
