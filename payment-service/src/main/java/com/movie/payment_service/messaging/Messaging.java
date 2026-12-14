package com.movie.payment_service.messaging;

public final class Messaging {
    public static final String PAYMENT_EXCHANGE = "payment.events";
    public static final String BOOKING_EXCHANGE = "booking.events";
    public static final String DEAD_LETTER_EXCHANGE = "movie.dlx";
    public static final String BOOKING_EVENTS_QUEUE = "payment.booking-events";
    public static final String DEAD_LETTER_QUEUE = "payment.dlq";
    public static final String BOOKING_DLQ = "booking.dlq";
    public static final String NOTIFICATION_DLQ = "notification.dlq";
    public static final String PAYMENT_SUCCEEDED = "payment.succeeded";
    public static final String PAYMENT_FAILED = "payment.failed";
    public static final String PAYMENT_REFUNDED = "payment.refunded";
    public static final String BOOKING_CONFIRMED = "booking.confirmed";
    public static final String BOOKING_REFUND_REQUESTED = "booking.refund-requested";

    private Messaging() {
    }
}
