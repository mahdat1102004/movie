package com.movie.booking_service.client;

import java.time.LocalDateTime;

public record ShowtimeInfo(
        String id,
        String movieId, String movieTitle, String moviePosterUrl, Integer movieDuration, String movieAgeRating,
        String cinemaId, String cinemaName, String cinemaAddress, String city,
        String roomId, String roomName,
        LocalDateTime startTime, LocalDateTime endTime,
        Long basePrice, String status
) {
}
