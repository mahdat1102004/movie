package com.movie.booking_service.client;

import java.util.List;

public record SeatMapInfo(String roomId, String roomName, Integer rowCount, Integer columnCount, List<Seat> seats) {

    public record Seat(String id, String rowName, String seatLabel, String seatType, Integer gridRow, Integer gridColumn) {
    }
}
