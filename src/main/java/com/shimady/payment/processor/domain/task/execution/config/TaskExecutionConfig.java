package com.shimady.payment.processor.domain.task.execution.config;

import com.shimady.payment.processor.domain.task.execution.config.properties.TaskExecutionProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

@Configuration
@ConditionalOnProperty(value = "task.execution.enabled", havingValue = "true")
public class TaskExecutionConfig {

    @Bean
    ThreadPoolExecutor taskExecutionExecutor(TaskExecutionProperties properties) {
        return new ThreadPoolExecutor(
                properties.getWorkerPoolSize(),
                properties.getWorkerPoolSize(),
                0L,
                TimeUnit.MILLISECONDS,
                new SynchronousQueue<>(),
                new ThreadPoolExecutor.AbortPolicy()
        );
    }
}
