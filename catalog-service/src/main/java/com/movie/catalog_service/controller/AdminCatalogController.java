package com.movie.catalog_service.controller;

import com.movie.catalog_service.dto.response.AdminOverviewResponse;
import com.movie.catalog_service.dto.response.CinemaResponse;
import com.movie.catalog_service.dto.response.MonthlyCapacityResponse;
import com.movie.catalog_service.dto.response.RoomResponse;
import com.movie.catalog_service.dto.response.ShowtimeCapacityResponse;
import com.movie.catalog_service.dto.response.ShowtimeResponse;
import com.movie.catalog_service.entity.ShowtimeStatus;
import com.movie.catalog_service.service.AdminCatalogService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/catalog/admin")
@RequiredArgsConstructor
public class AdminCatalogController {
    private final AdminCatalogService adminCatalogService;

    @GetMapping("/overview")
    public AdminOverviewResponse overview() {
        return adminCatalogService.overview();
    }

    @GetMapping("/showtimes")
    public List<ShowtimeResponse> showtimes(@RequestParam(required = false)
                                            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                            @RequestParam(required = false)
                                            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                            @RequestParam(required = false) String movieId,
                                            @RequestParam(required = false) String cinemaId,
                                            @RequestParam(required = false) ShowtimeStatus status) {
        return adminCatalogService.showtimes(from, to, movieId, cinemaId, status);
    }

    @GetMapping("/capacity")
    public List<ShowtimeCapacityResponse> capacity(@RequestParam(required = false)
                                                   @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                                   @RequestParam(required = false)
                                                   @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return adminCatalogService.capacity(from, to);
    }

    @GetMapping("/capacity/monthly")
    public List<MonthlyCapacityResponse> monthlyCapacity(@RequestParam(required = false)
                                                         @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                                         @RequestParam(required = false)
                                                         @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return adminCatalogService.monthlyCapacity(from, to);
    }

    @GetMapping("/rooms")
    public List<RoomResponse> rooms() {
        return adminCatalogService.rooms();
    }

    @GetMapping("/cinemas")
    public List<CinemaResponse> cinemas() {
        return adminCatalogService.cinemas();
    }
}
