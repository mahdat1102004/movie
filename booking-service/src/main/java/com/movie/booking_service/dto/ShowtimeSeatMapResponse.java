package com.movie.booking_service.dto;

import java.time.LocalDateTime;
import java.util.List;

public record ShowtimeSeatMapResponse(
        String showtimeId, String roomId, String roomName,
        Integer rowCount, Integer columnCount,
        LocalDateTime startTime, boolean bookable,
        int maxSeatsPerBooking, int holdMinutes,
        List<Seat> seats
) {
    public record Seat(String id, String rowName, String seatLabel, String seatType,
                       Integer gridRow, Integer gridColumn, Long price, SeatStatus status) {
    }
}
