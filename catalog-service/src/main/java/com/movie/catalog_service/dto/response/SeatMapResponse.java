package com.movie.catalog_service.dto.response;

import java.util.List;

public record SeatMapResponse(String roomId, String roomName, Integer rowCount, Integer columnCount,
                              List<SeatResponse> seats) {
}
