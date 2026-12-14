package com.movie.notification_service.messaging;

public record PaymentEvent(
        String eventId,
        String type,
        String paymentId,
        String txnRef,
        String bookingId,
        String userId,
        Long amount,
        String transactionNo,
        String bankCode,
        String source,
        String reason,
        String occurredAt
) {
}
