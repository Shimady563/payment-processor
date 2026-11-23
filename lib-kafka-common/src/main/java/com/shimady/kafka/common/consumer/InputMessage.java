package com.shimady.kafka.common.consumer;

import org.jspecify.annotations.NonNull;

public interface InputMessage {

    @NonNull String getMessageId();
}
