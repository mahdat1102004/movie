package com.movie.catalog_service.controller;

import com.movie.catalog_service.dto.request.ShowtimeRequest;
import com.movie.catalog_service.dto.response.ShowtimeResponse;
import com.movie.catalog_service.service.ShowtimeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/catalog/showtimes")
@RequiredArgsConstructor
public class ShowtimeController {

    private final ShowtimeService showtimeService;

    /** VD: /showtimes/movie/{id}?date=2026-12-05&city=Hà Nội (không có date = hôm nay) */
    @GetMapping("/movie/{movieId}")
    public List<ShowtimeResponse> byMovie(@PathVariable String movieId,
                                          @RequestParam(required = false)
                                          @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                                          @RequestParam(required = false) String city) {
        return showtimeService.byMovieAndDate(movieId, date, city);
    }

    @GetMapping("/movie/{movieId}/dates")
    public List<LocalDate> availableDates(@PathVariable String movieId) {
        return showtimeService.availableDates(movieId);
    }

    @GetMapping("/cinema/{cinemaId}")
    public List<ShowtimeResponse> byCinema(@PathVariable String cinemaId,
                                           @RequestParam(required = false)
                                           @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return showtimeService.byCinemaAndDate(cinemaId, date);
    }

    @GetMapping("/{id}")
    public ShowtimeResponse getById(@PathVariable String id) {
        return showtimeService.getById(id);
    }

    @PostMapping
    public ResponseEntity<ShowtimeResponse> create(@Valid @RequestBody ShowtimeRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(showtimeService.create(request));
    }

    @PatchMapping("/{id}/cancel")
    public ShowtimeResponse cancel(@PathVariable String id) {
        return showtimeService.cancel(id);
    }
}
