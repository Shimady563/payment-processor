package com.shimady.kafka.common.consumer;

import java.util.List;

public interface MessageProcessingIntegrationService<T extends InputMessage> {

    void process(T object);

    default void process(List<T> records) {
        records.forEach(this::process);
    }
}
