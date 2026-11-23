package com.shimady.payment.processor.domain.task.repository;

import com.shimady.payment.processor.domain.task.model.Task;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TaskRepository extends JpaRepository<Task, String> {
}
