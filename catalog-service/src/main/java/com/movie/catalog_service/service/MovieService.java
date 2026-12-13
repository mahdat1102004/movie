package com.movie.catalog_service.service;

import com.movie.catalog_service.dto.request.MovieRequest;
import com.movie.catalog_service.dto.response.MovieResponse;
import com.movie.catalog_service.dto.response.PageResponse;
import com.movie.catalog_service.entity.Movie;
import com.movie.catalog_service.entity.MovieStatus;
import com.movie.catalog_service.exception.BadRequestException;
import com.movie.catalog_service.exception.ResourceNotFoundException;
import com.movie.catalog_service.repository.MovieRepository;
import com.movie.catalog_service.repository.ShowtimeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class MovieService {

    private final MovieRepository movieRepository;
    private final ShowtimeRepository showtimeRepository;

    @Transactional(readOnly = true)
    public PageResponse<MovieResponse> search(MovieStatus status, String keyword, int page, int size) {
        // Sắp chiếu: phim ra mắt sớm nhất lên đầu; còn lại: phim mới nhất lên đầu
        var direction = status == MovieStatus.COMING_SOON ? Sort.Direction.ASC : Sort.Direction.DESC;
        var pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
                Sort.by(direction, "releaseDate").and(Sort.by("title")));
        String kw = StringUtils.hasText(keyword) ? keyword.trim() : null;
        return PageResponse.of(movieRepository.search(status, kw, pageable), MovieResponse::from);
    }

    @Transactional(readOnly = true)
    public MovieResponse getById(String id) {
        return MovieResponse.from(find(id));
    }

    @Transactional
    public MovieResponse create(MovieRequest req) {
        Movie movie = new Movie();
        apply(movie, req);
        return MovieResponse.from(movieRepository.save(movie));
    }

    @Transactional
    public MovieResponse update(String id, MovieRequest req) {
        Movie movie = find(id);
        apply(movie, req);
        return MovieResponse.from(movie);
    }

    @Transactional
    public void delete(String id) {
        Movie movie = find(id);
        if (showtimeRepository.existsByMovieId(id)) {
            throw new BadRequestException(
                    "Phim đã có suất chiếu, không thể xóa. Hãy chuyển trạng thái sang Ngừng chiếu (ENDED).");
        }
        movieRepository.delete(movie);
    }

    Movie find(String id) {
        return movieRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("phim", id));
    }

    private void apply(Movie m, MovieRequest r) {
        m.setTitle(r.title().trim());
        m.setGenre(r.genre());
        m.setDuration(r.duration());
        m.setReleaseDate(r.releaseDate());
        m.setCountry(r.country());
        m.setLanguage(r.language());
        m.setAgeRating(StringUtils.hasText(r.ageRating()) ? r.ageRating() : null);
        m.setDirector(r.director());
        m.setActors(r.actors());
        m.setDescription(r.description());
        m.setPosterUrl(StringUtils.hasText(r.posterUrl()) ? r.posterUrl().trim() : null);
        m.setTrailerUrl(StringUtils.hasText(r.trailerUrl()) ? r.trailerUrl().trim() : null);
        m.setStatus(r.status() != null ? r.status() : MovieStatus.COMING_SOON);
    }
}
