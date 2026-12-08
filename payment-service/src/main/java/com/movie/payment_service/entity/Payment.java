package com.movie.payment_service.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "payments", indexes = {
        @Index(name = "idx_payment_booking", columnList = "booking_id"),
        @Index(name = "idx_payment_status_created", columnList = "status, created_at")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Payment {
    @Id
    @Column(length = 36)
    private String id;

    @Column(name = "txn_ref", nullable = false, unique = true, length = 40)
    private String txnRef;

    @Column(name = "booking_id", nullable = false, length = 36)
    private String bookingId;

    @Column(name = "user_id", nullable = false, length = 36)
    private String userId;

    @Column(name = "user_name", length = 100)
    private String userName;

    @Column(nullable = false)
    private Long amount;

    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentStatus status;

    @Column(nullable = false, length = 10)
    private String mode;

    @Column(name = "order_info")
    private String orderInfo;

    @Column(name = "pay_url", length = 2000)
    private String payUrl;

    @Column(name = "create_date", length = 14)
    private String createDate;

    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    @Column(name = "bank_code", length = 20)
    private String bankCode;

    @Column(name = "transaction_no", length = 30)
    private String transactionNo;

    @Column(name = "response_code", length = 10)
    private String responseCode;

    @Column(name = "transaction_status", length = 10)
    private String transactionStatus;

    @Column(name = "pay_date", length = 14)
    private String payDate;

    @Column(name = "paid_at")
    private LocalDateTime paidAt;

    @Column(name = "confirm_source", length = 20)
    private String confirmSource;

    @Column(name = "booking_confirmed_at")
    private LocalDateTime bookingConfirmedAt;

    @Column(name = "confirm_republish_count", nullable = false, columnDefinition = "int default 0")
    @Builder.Default
    private int confirmRepublishCount = 0;

    @Column(name = "refund_kind", length = 30)
    private String refundKind;

    @Column(name = "refund_reason")
    private String refundReason;

    @Column(name = "refund_attempts", nullable = false, columnDefinition = "int default 0")
    @Builder.Default
    private int refundAttempts = 0;

    @Column(name = "refund_requested_at")
    private LocalDateTime refundRequestedAt;

    @Column(name = "refunded_at")
    private LocalDateTime refundedAt;

    @Column(name = "refund_transaction_no", length = 30)
    private String refundTransactionNo;

    @Column(name = "last_error", length = 500)
    private String lastError;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Version
    @Column(nullable = false, columnDefinition = "bigint default 0")
    @Builder.Default
    private long version = 0;

    @PrePersist
    void prePersist() {
        if (id == null) id = UUID.randomUUID().toString();
    }

    public void setLastError(String lastError) {
        this.lastError = lastError == null || lastError.length() <= 500 ? lastError : lastError.substring(0, 500);
    }
}
