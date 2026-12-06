package com.movie.catalog_service.dto.response;

public record MonthlyCapacityResponse(
        String month, String movieId, String movieTitle, String posterUrl,
        String cinemaId, String cinemaName, long showtimes, long seats
) {
}
