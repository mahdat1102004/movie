package com.movie.catalog_service.dto.response;

import com.movie.catalog_service.entity.Room;

public record RoomResponse(String id, String cinemaId, String cinemaName, String name,
                           Integer rowCount, Integer columnCount, Integer totalSeats, Boolean active) {
    public static RoomResponse from(Room r) {
        return new RoomResponse(r.getId(), r.getCinema().getId(), r.getCinema().getName(), r.getName(),
                r.getRowCount(), r.getColumnCount(), r.getRowCount() * r.getColumnCount(), r.getActive());
    }
}
