package com.movie.payment_service.entity;

public enum PaymentStatus {
    PENDING,
    SUCCESS,
    FAILED,
    EXPIRED,
    REFUND_PENDING,
    REFUNDED,
    REFUND_FAILED
}
