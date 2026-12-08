package com.movie.booking_service.dto;

import com.movie.booking_service.entity.Booking;
import com.movie.booking_service.entity.BookingSeat;
import com.movie.booking_service.entity.BookingStatus;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

public record BookingResponse(
        String id, String showtimeId,
        String movieId, String movieTitle, String moviePosterUrl,
        String cinemaName, String roomName, LocalDateTime startTime,
        BookingStatus status, Long totalPrice,
        LocalDateTime createdAt, LocalDateTime expiresAt, long secondsLeft,
        String cancelReason,
        LocalDateTime paidAt, String paymentRef,
        String refundStatus, String refundReason, LocalDateTime refundedAt, LocalDateTime cancelledAt,
        LocalDateTime cancellableUntil, boolean cancellable,
        String ticketCode,
        List<Seat> seats
) {
    public record Seat(String seatId, String seatLabel, String seatType, String ticketType, String ticketLabel,
                       Long price) {
        static Seat from(BookingSeat s) {
            var t = s.effectiveTicketType();
            return new Seat(s.getSeatId(), s.getSeatLabel(), s.getSeatType(), t.name(), t.label(), s.getPrice());
        }
    }

    public static BookingResponse from(Booking b, LocalDateTime now) {
        return from(b, now, -1);
    }

    public static BookingResponse from(Booking b, LocalDateTime now, int cancelCutoffMinutes) {
        long secondsLeft = b.getStatus().holdsSeats() && b.getExpiresAt() != null
                ? Math.max(0, Duration.between(now, b.getExpiresAt()).getSeconds())
                : 0;
        LocalDateTime cancellableUntil = b.getStatus() == BookingStatus.PAID && b.getStartTime() != null && cancelCutoffMinutes >= 0
                ? b.getStartTime().minusMinutes(cancelCutoffMinutes) : null;
        boolean cancellable = cancellableUntil != null && now.isBefore(cancellableUntil);
        return new BookingResponse(b.getId(), b.getShowtimeId(),
                b.getMovieId(), b.getMovieTitle(), b.getMoviePosterUrl(),
                b.getCinemaName(), b.getRoomName(), b.getStartTime(),
                b.getStatus(), b.getTotalPrice(),
                b.getCreatedAt(), b.getExpiresAt(), secondsLeft,
                b.getCancelReason(),
                b.getPaidAt(), b.getPaymentRef(),
                b.getRefundStatus(), b.getRefundReason(), b.getRefundedAt(), b.getCancelledAt(),
                cancellableUntil, cancellable,
                b.getStatus() == BookingStatus.PAID ? ticketCode(b) : null,
                b.getSeats().stream().map(Seat::from).toList());
    }

    public static String ticketCode(Booking b) {
        return "CINETICKET-" + b.getId().replace("-", "").substring(0, 12).toUpperCase();
    }
}
