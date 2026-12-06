package com.movie.catalog_service.dto.response;

import com.movie.catalog_service.entity.Movie;
import com.movie.catalog_service.entity.MovieStatus;

import java.time.LocalDate;

public record MovieResponse(
        String id, String title, String genre, Integer duration, LocalDate releaseDate,
        String country, String language, String ageRating, String director, String actors,
        String description, String posterUrl, String trailerUrl, MovieStatus status
) {
    public static MovieResponse from(Movie m) {
        return new MovieResponse(m.getId(), m.getTitle(), m.getGenre(), m.getDuration(), m.getReleaseDate(),
                m.getCountry(), m.getLanguage(), m.getAgeRating(), m.getDirector(), m.getActors(),
                m.getDescription(), m.getPosterUrl(), m.getTrailerUrl(), m.getStatus());
    }
}
