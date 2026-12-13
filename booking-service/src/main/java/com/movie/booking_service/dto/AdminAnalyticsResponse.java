package com.movie.booking_service.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record AdminAnalyticsResponse(
        LocalDate from,
        LocalDate to,
        List<ShowtimeSales> showtimes,
        List<TicketMix> ticketMix,
        Customers customers
) {
    public record ShowtimeSales(String showtimeId, String movieId, String movieTitle, String cinemaName,
                                LocalDateTime startTime, long tickets, long revenue, long bookings) {
    }

    public record TicketMix(String code, String label, long tickets, long revenue) {
    }

    public record Customers(long buyers, long repeatBuyers, long bookings, double avgTicketsPerBooking,
                            long avgOrderValue) {
    }
}
