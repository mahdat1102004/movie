package com.movie.booking_service.dto;

import com.movie.booking_service.entity.Booking;
import com.movie.booking_service.entity.BookingStatus;

import java.time.LocalDateTime;

public record InternalBookingResponse(
        String id, String userId, String userName, BookingStatus status, Long totalPrice,
        LocalDateTime expiresAt, LocalDateTime startTime, String movieTitle, String cinemaName,
        String paymentTxnRef, String paymentRef, String refundStatus, String refundReason
) {
    public static InternalBookingResponse from(Booking b) {
        return new InternalBookingResponse(b.getId(), b.getUserId(), b.getUserName(), b.getStatus(), b.getTotalPrice(),
                b.getExpiresAt(), b.getStartTime(), b.getMovieTitle(), b.getCinemaName(),
                b.getPaymentTxnRef(), b.getPaymentRef(), b.getRefundStatus(), b.getRefundReason());
    }
}
