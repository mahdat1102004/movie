package com.movie.catalog_service.dto.response;

import java.util.List;

/** Sơ đồ ghế của 1 phòng: kích thước lưới + danh sách ghế */
public record SeatMapResponse(String roomId, String roomName, Integer rowCount, Integer columnCount,
                              List<SeatResponse> seats) {
}
