package com.movie.payment_service.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "reconcile_items", indexes = @Index(name = "idx_reconcile_item_booking", columnList = "booking_id"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReconcileItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "run_id", nullable = false)
    private ReconcileRun run;

    @Column(name = "payment_id", length = 36)
    private String paymentId;

    @Column(name = "txn_ref", length = 40)
    private String txnRef;

    @Column(name = "booking_id", length = 36)
    private String bookingId;

    private Long amount;

    @Column(nullable = false, length = 30)
    private String action;

    @Column(length = 500)
    private String detail;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
}
