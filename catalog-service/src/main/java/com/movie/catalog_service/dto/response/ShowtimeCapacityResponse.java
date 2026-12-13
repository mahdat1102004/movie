package com.movie.catalog_service.dto.response;

import java.time.LocalDateTime;

public record ShowtimeCapacityResponse(
        String showtimeId, String movieId, String movieTitle,
        String cinemaId, String cinemaName, String roomName,
        LocalDateTime startTime, Long basePrice, long seats
) {
}
