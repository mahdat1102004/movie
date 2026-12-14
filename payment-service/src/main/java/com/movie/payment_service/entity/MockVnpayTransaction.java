package com.movie.payment_service.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "mock_vnpay_transactions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MockVnpayTransaction {
    @Id
    @Column(name = "txn_ref", length = 40)
    private String txnRef;

    @Column(nullable = false)
    private Long amount;

    @Column(name = "response_code", length = 10)
    private String responseCode;

    @Column(name = "transaction_status", length = 10)
    private String transactionStatus;

    @Column(name = "transaction_no", length = 30)
    private String transactionNo;

    @Column(name = "bank_code", length = 20)
    private String bankCode;

    @Column(name = "pay_date", length = 14)
    private String payDate;

    @Column(nullable = false)
    private boolean refunded;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
}
