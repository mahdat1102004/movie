package com.movie.catalog_service.controller;

import com.movie.catalog_service.dto.request.MovieRequest;
import com.movie.catalog_service.dto.response.MovieResponse;
import com.movie.catalog_service.dto.response.PageResponse;
import com.movie.catalog_service.entity.MovieStatus;
import com.movie.catalog_service.service.MovieService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/catalog/movies")
@RequiredArgsConstructor
public class MovieController {

    private final MovieService movieService;

    /** VD: /movies?status=NOW_SHOWING&keyword=avatar&page=0&size=12 */
    @GetMapping
    public PageResponse<MovieResponse> search(@RequestParam(required = false) MovieStatus status,
                                              @RequestParam(required = false) String keyword,
                                              @RequestParam(defaultValue = "0") int page,
                                              @RequestParam(defaultValue = "12") int size) {
        return movieService.search(status, keyword, page, size);
    }

    @GetMapping("/{id}")
    public MovieResponse getById(@PathVariable String id) {
        return movieService.getById(id);
    }

    @PostMapping
    public ResponseEntity<MovieResponse> create(@Valid @RequestBody MovieRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(movieService.create(request));
    }

    @PutMapping("/{id}")
    public MovieResponse update(@PathVariable String id, @Valid @RequestBody MovieRequest request) {
        return movieService.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id) {
        movieService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
