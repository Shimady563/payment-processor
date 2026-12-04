package com.shimady.payment.processor.domain.task.model;

import com.shimady.payment.processor.domain.common.repository.DbConst;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Duration;
import java.time.ZonedDateTime;
import java.util.UUID;


@Getter
@Setter
@Entity
@Table(schema = DbConst.SCHEMA, name = "task")
public class Task {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE)
    @SequenceGenerator(schema = DbConst.SCHEMA, sequenceName = "task_id_seq")
    private Long id;

    @Column(name = "messageId", nullable = false, unique = true)
    private UUID messageId;

    @Column(name = "name", nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private TaskStatus status;

    @Column(name = "workload_time", nullable = false)
    private Duration workloadTime;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private ZonedDateTime createdAt;

    @Column(name = "next_attempt_at", nullable = false)
    private ZonedDateTime nextAttemptAt;

    @Column(name = "started_at")
    private ZonedDateTime startedAt;

    @Column(name = "finished_at")
    private ZonedDateTime finishedAt;

    @Column(name = "lease_until")
    private ZonedDateTime leaseUntil;

    @Column(name = "attempt_id")
    private UUID attemptId;

    @Column(name = "attempt", nullable = false)
    private Integer attempt;

    @Column(name = "progress")
    private Integer progress;

    @Column(name = "result_description")
    private String resultDescription;

    @Version
    @Column(name = "optimistic_locking_version", nullable = false)
    private long optimisticLockingVersion;
}
