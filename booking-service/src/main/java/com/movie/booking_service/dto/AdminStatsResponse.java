package com.movie.booking_service.dto;

import java.time.LocalDate;
import java.util.List;

public record AdminStatsResponse(
        LocalDate from,
        LocalDate to,
        long revenue,
        long ticketsSold,
        long paidBookings,
        long pendingBookings,
        long cancelledBookings,
        long expiredBookings,
        long customers,
        long previousRevenue,
        List<DayPoint> revenueByDay,
        List<MovieStat> topMovies,
        List<NamedStat> byCinema,
        List<NamedStat> bySeatType
) {
    public record DayPoint(LocalDate date, long revenue, long tickets) {
    }

    public record MovieStat(String movieId, String movieTitle, String posterUrl,
                            long tickets, long revenue, long bookings) {
    }

    public record NamedStat(String name, long tickets, long revenue) {
    }
}
