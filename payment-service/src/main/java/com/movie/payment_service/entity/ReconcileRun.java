package com.movie.payment_service.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "reconcile_runs", indexes = @Index(name = "idx_reconcile_started", columnList = "started_at"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReconcileRun {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "trigger_by", nullable = false, length = 100)
    private String triggerBy;

    @Column(name = "started_at", nullable = false)
    private LocalDateTime startedAt;

    @Column(name = "finished_at")
    private LocalDateTime finishedAt;

    private int scanned;
    private int confirmed;
    private int cancelled;
    private int republished;
    private int refunded;
    private int incidents;
    private int errors;

    @Column(name = "duration_ms")
    private long durationMs;

    @OneToMany(mappedBy = "run", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    @Builder.Default
    private List<ReconcileItem> items = new ArrayList<>();
}
