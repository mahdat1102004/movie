package com.movie.catalog_service.dto.response;

import com.movie.catalog_service.entity.Showtime;
import com.movie.catalog_service.entity.ShowtimeStatus;

import java.time.LocalDateTime;

public record ShowtimeResponse(
        String id,
        String movieId, String movieTitle, String moviePosterUrl, Integer movieDuration, String movieAgeRating,
        String cinemaId, String cinemaName, String cinemaAddress, String city,
        String roomId, String roomName,
        LocalDateTime startTime, LocalDateTime endTime,
        Long basePrice, String format, ShowtimeStatus status
) {
    public static ShowtimeResponse from(Showtime s) {
        var m = s.getMovie();
        var r = s.getRoom();
        var c = r.getCinema();
        return new ShowtimeResponse(s.getId(),
                m.getId(), m.getTitle(), m.getPosterUrl(), m.getDuration(), m.getAgeRating(),
                c.getId(), c.getName(), c.getAddress(), c.getCity(),
                r.getId(), r.getName(),
                s.getStartTime(), s.getEndTime(), s.getBasePrice(),
                s.getFormat() == null ? Showtime.DEFAULT_FORMAT : s.getFormat(), s.getStatus());
    }
}
