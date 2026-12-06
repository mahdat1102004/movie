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
        long secondsLeft = b.getStatus().holdsSeats() && b.getExpiresAt() != null
                ? Math.max(0, Duration.between(now, b.getExpiresAt()).getSeconds())
                : 0;
        return new BookingResponse(b.getId(), b.getShowtimeId(),
                b.getMovieId(), b.getMovieTitle(), b.getMoviePosterUrl(),
                b.getCinemaName(), b.getRoomName(), b.getStartTime(),
                b.getStatus(), b.getTotalPrice(),
                b.getCreatedAt(), b.getExpiresAt(), secondsLeft,
                b.getCancelReason(),
                b.getPaidAt(), b.getPaymentRef(),
                b.getSeats().stream().map(Seat::from).toList());
    }
}
