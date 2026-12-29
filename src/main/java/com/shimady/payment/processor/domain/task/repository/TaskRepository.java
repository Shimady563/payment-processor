package com.shimady.payment.processor.domain.task.repository;

import com.shimady.payment.processor.domain.task.model.Task;
import com.shimady.payment.processor.domain.task.model.TaskStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZonedDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TaskRepository extends JpaRepository<Task, Long>, JpaSpecificationExecutor<Task> {

    @Query("""
            from Task t
            where t.status = TaskStatus.NEW
                and t.nextAttemptAt <= :now
            order by t.id
            limit 1
            """)
    Optional<Task> findReadyForProcessing(@Param("now") ZonedDateTime now);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update Task t
            set t.progress = :progress,
                t.optimisticLockingVersion = t.optimisticLockingVersion + 1,
                t.leaseUntil = :prolongLeaseUntil
            where t.id = :id
                and t.attemptId = :attemptId
                and t.status = :currentStatus
                and t.progress <= :progress
                and t.leaseUntil <= :prolongLeaseUntil
                and t.leaseUntil > :now
            """)
    int updateProgress(
            @Param("id") Long id,
            @Param("attemptId") UUID attemptId,
            @Param("currentStatus") TaskStatus currentStatus,
            @Param("progress") int progress,
            @Param("prolongLeaseUntil") ZonedDateTime prolongLeaseUntil,
            @Param("now") ZonedDateTime now
    );

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update Task t
            set t.progress = :progress,
                t.status = :resultingStatus,
                t.resultDescription = :result,
                t.optimisticLockingVersion = t.optimisticLockingVersion + 1,
                t.finishedAt = :finishedAt
            where t.id = :id
                and t.attemptId = :attemptId
                and t.status = :currentStatus
                and t.progress <= :progress
                and t.leaseUntil > :finishedAt
            """)
    int updateResult(
            @Param("id") Long id,
            @Param("attemptId") UUID attemptId,
            @Param("currentStatus") TaskStatus currentStatus,
            @Param("resultingStatus") TaskStatus resultStatus,
            @Param("progress") int progress,
            @Param("result") String result,
            @Param("finishedAt") ZonedDateTime finishedAt
    );

    @Query("""
            from Task t
            where t.status = TaskStatus.IN_PROGRESS
                and t.leaseUntil <= :now
            order by t.id
            limit :batchSize
            """)
    List<Task> findTimedOut(@Param("now") ZonedDateTime now, @Param("batchSize") Integer batchSize);

    Optional<Task> findByIdAndStatus(Long id, TaskStatus status);

    @Transactional
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            delete from Task t
            where t.finishedAt <= :dateTime
            """)
    int deleteFinishedBefore(@Param("dateTime") ZonedDateTime dateTime);
}
