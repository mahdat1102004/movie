package com.movie.payment_service.client;

import java.time.LocalDateTime;

public record BookingInfo(
        String id, String userId, String userName, String status, Long totalPrice,
        LocalDateTime expiresAt, LocalDateTime startTime, String movieTitle, String cinemaName,
        String paymentTxnRef, String paymentRef, String refundStatus, String refundReason
) {
}
