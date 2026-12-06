package com.movie.catalog_service.dto.response;

public record AdminOverviewResponse(
        long totalMovies,
        long nowShowing,
        long comingSoon,
        long ended,
        long activeCinemas,
        long activeRooms,
        long upcomingShowtimes,
        long todayShowtimes
) {
}
