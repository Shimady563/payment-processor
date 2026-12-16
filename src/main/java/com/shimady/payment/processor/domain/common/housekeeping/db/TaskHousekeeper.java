package com.shimady.payment.processor.domain.common.housekeeping.db;

import com.shimady.payment.processor.domain.common.housekeeping.AbstractHousekeeper;
import com.shimady.payment.processor.domain.task.repository.TaskRepository;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.ZonedDateTime;

@Component
public class TaskHousekeeper extends AbstractHousekeeper {
    private final TaskRepository repository;

    public TaskHousekeeper(Environment environment, Clock clock, TaskRepository repository) {
        super(environment, clock);
        this.repository = repository;
    }

    @Override
    public void deleteBefore(ZonedDateTime dateTime) {
        repository.deleteFinishedBefore(dateTime);
    }

    @Override
    public String getName() {
        return "task";
    }
}
