package com.shimady.payment.processor.domain.task.execution.config;

import com.shimady.payment.processor.domain.task.execution.config.properties.TaskExecutionProperties;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.jvm.ExecutorServiceMetrics;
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
    ThreadPoolExecutor taskExecutionExecutor(MeterRegistry meterRegistry, TaskExecutionProperties properties) {
        ThreadPoolExecutor executor = new ThreadPoolExecutor(
                properties.getWorkerPoolSize(),
                properties.getWorkerPoolSize(),
                0L,
                TimeUnit.MILLISECONDS,
                new SynchronousQueue<>(),
                new ThreadPoolExecutor.AbortPolicy()
        );
        ExecutorServiceMetrics.monitor(
                meterRegistry,
                executor,
                "taskExecutionExecutor"
        );
        return executor;
    }
}
