package com.shimady.kafka.common.consumer;

import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.listener.ConsumerRecordRecoverer;

@Slf4j
public class LoggingConsumerRecordRecoverer implements ConsumerRecordRecoverer {

    @Override
    public void accept(ConsumerRecord<?, ?> record, Exception e) {
        log.error("Message processing ended with an error after max retry attempts. Topic: [{}]", record.topic(), e);
        log.debug("Full message: {}", record);
    }
}
