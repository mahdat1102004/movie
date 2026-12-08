package com.movie.notification_service.messaging;

import java.util.List;

public record BookingEvent(
        String eventId,
        String type,
        String bookingId,
        String userId,
        String userName,
        String txnRef,
        String paymentRef,
        String ticketCode,
        String movieTitle,
        String cinemaName,
        String roomName,
        String startTime,
        List<String> seats,
        Long totalPrice,
        String kind,
        String reason,
        String occurredAt
) {
}
