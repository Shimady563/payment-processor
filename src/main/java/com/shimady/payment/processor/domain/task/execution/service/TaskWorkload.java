package com.shimady.payment.processor.domain.task.execution.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class TaskWorkload {

    public void execute(long durationMs) throws InterruptedException {
        Thread.sleep(durationMs);
    }
}
