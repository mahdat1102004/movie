package com.movie.notification_service.messaging;

public final class Messaging {
    public static final String PAYMENT_EXCHANGE = "payment.events";
    public static final String BOOKING_EXCHANGE = "booking.events";
    public static final String DEAD_LETTER_EXCHANGE = "movie.dlx";
    public static final String TICKET_EMAIL_QUEUE = "notification.ticket-email";
    public static final String REFUND_EMAIL_QUEUE = "notification.refund-email";
    public static final String DEAD_LETTER_QUEUE = "notification.dlq";
    public static final String BOOKING_CONFIRMED = "booking.confirmed";
    public static final String PAYMENT_REFUNDED = "payment.refunded";

    private Messaging() {
    }
}
