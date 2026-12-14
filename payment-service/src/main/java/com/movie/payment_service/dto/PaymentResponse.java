package com.movie.payment_service.dto;

import com.movie.payment_service.entity.Payment;
import com.movie.payment_service.entity.PaymentStatus;

import java.time.LocalDateTime;
import java.util.Map;

public record PaymentResponse(
        String id, String txnRef, String bookingId, String userName, Long amount, PaymentStatus status, String mode,
        String payUrl, LocalDateTime expiresAt, String bankCode, String transactionNo, String responseCode,
        LocalDateTime paidAt, String confirmSource, LocalDateTime bookingConfirmedAt,
        String refundKind, String refundReason, int refundAttempts, LocalDateTime refundedAt,
        String lastError, LocalDateTime createdAt, LocalDateTime updatedAt,
        Map<String, String> formFields,
        Map<String, Object> transfer
) {
    public static PaymentResponse from(Payment p) {
        return from(p, null, null);
    }

    public static PaymentResponse from(Payment p, Map<String, String> formFields) {
        return from(p, formFields, null);
    }

    public static PaymentResponse from(Payment p, Map<String, String> formFields, Map<String, Object> transfer) {
        return new PaymentResponse(p.getId(), p.getTxnRef(), p.getBookingId(), p.getUserName(), p.getAmount(), p.getStatus(),
                p.getMode(), p.getStatus() == PaymentStatus.PENDING ? p.getPayUrl() : null, p.getExpiresAt(), p.getBankCode(),
                p.getTransactionNo(), p.getResponseCode(), p.getPaidAt(), p.getConfirmSource(), p.getBookingConfirmedAt(),
                p.getRefundKind(), p.getRefundReason(), p.getRefundAttempts(), p.getRefundedAt(), p.getLastError(),
                p.getCreatedAt(), p.getUpdatedAt(), p.getStatus() == PaymentStatus.PENDING ? formFields : null,
                p.getStatus() == PaymentStatus.PENDING ? transfer : null);
    }
}
