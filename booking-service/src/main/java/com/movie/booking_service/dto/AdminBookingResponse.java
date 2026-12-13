package com.movie.booking_service.dto;

import com.movie.booking_service.entity.Booking;
import com.movie.booking_service.entity.BookingSeat;
import com.movie.booking_service.entity.BookingStatus;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public record AdminBookingResponse(
        String id, String userId, String userName,
        String showtimeId, String movieId, String movieTitle,
        String cinemaName, String roomName, LocalDateTime startTime,
        BookingStatus status, Long totalPrice, LocalDateTime createdAt,
        String cancelReason, List<String> seats, String tickets
) {
    public static AdminBookingResponse from(Booking b) {
        return new AdminBookingResponse(b.getId(), b.getUserId(), b.getUserName(),
                b.getShowtimeId(), b.getMovieId(), b.getMovieTitle(),
                b.getCinemaName(), b.getRoomName(), b.getStartTime(),
                b.getStatus(), b.getTotalPrice(), b.getCreatedAt(),
                b.getCancelReason(), b.getSeats().stream().map(BookingSeat::getSeatLabel).toList(), ticketSummary(b));
    }

    private static String ticketSummary(Booking b) {
        Map<String, Long> counts = b.getSeats().stream()
                .collect(Collectors.groupingBy(s -> s.effectiveTicketType().label(), LinkedHashMap::new, Collectors.counting()));
        return counts.entrySet().stream().map(e -> e.getValue() + " " + e.getKey()).collect(Collectors.joining(", "));
    }
}
