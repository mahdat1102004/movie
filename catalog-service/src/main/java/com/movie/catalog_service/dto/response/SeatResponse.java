package com.movie.catalog_service.dto.response;

import com.movie.catalog_service.entity.Seat;
import com.movie.catalog_service.entity.SeatType;

public record SeatResponse(String id, String rowName, String seatLabel, SeatType seatType,
                           Integer gridRow, Integer gridColumn) {
    public static SeatResponse from(Seat s) {
        return new SeatResponse(s.getId(), s.getRowName(), s.getSeatLabel(), s.getSeatType(),
                s.getGridRow(), s.getGridColumn());
    }
}
