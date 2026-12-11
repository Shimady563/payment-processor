package com.shimady.payment.processor.domain.task.repository;

import com.shimady.payment.processor.domain.task.model.Task;
import com.shimady.payment.processor.domain.task.model.Task_;
import org.springframework.data.jpa.domain.Specification;

import java.util.UUID;

import static com.shimady.payment.processor.domain.common.repository.JpaSpecificationUtil.equalIfNotNull;

public class TaskSpecification {

    public static Specification<Task> getForIdAndMessageId(Long id, UUID messageId) {
        return Specification.<Task>unrestricted()
                .and(hasId(id))
                .and(hasMessageId(messageId));
    }

    public static Specification<Task> hasId(Long id) {
        return equalIfNotNull(id, Task_.id);
    }

    public static Specification<Task> hasMessageId(UUID messageId) {
        return equalIfNotNull(messageId, Task_.messageId);
    }
}
