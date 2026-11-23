package com.shimady.kafka.common.consumer;

import org.apache.kafka.clients.consumer.ConsumerRecord;

import java.nio.charset.StandardCharsets;

public record InputMessage(
        String messageId,
        String payload
) {

    public static InputMessage from(ConsumerRecord<String, String> record) {
        String messageId = record.key() != null ?
                record.key() :
                new String(record.headers().lastHeader("messageId").value(), StandardCharsets.UTF_8);
        return new InputMessage(messageId, record.value());
    }
}
