package com.movie.booking_service.dto;

import java.time.LocalDate;
import java.util.List;

public record AdminBreakdownResponse(LocalDate from, LocalDate to, List<Row> rows) {
    public record Row(String month, String movieId, String movieTitle, String cinemaName,
                      long tickets, long revenue, long bookings) {
    }
}
