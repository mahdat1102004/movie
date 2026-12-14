package com.movie.catalog_service.controller;

import com.movie.catalog_service.dto.request.CinemaRequest;
import com.movie.catalog_service.dto.request.CloneCinemaRequest;
import com.movie.catalog_service.dto.response.CloneCinemaResponse;
import com.movie.catalog_service.service.CinemaCloneService;
import com.movie.catalog_service.dto.response.CinemaResponse;
import com.movie.catalog_service.service.CinemaService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/catalog/cinemas")
@RequiredArgsConstructor
public class CinemaController {

    private final CinemaService cinemaService;
    private final CinemaCloneService cinemaCloneService;

    @GetMapping
    public List<CinemaResponse> list(@RequestParam(required = false) String city) {
        return cinemaService.list(city);
    }

    @GetMapping("/{id}")
    public CinemaResponse getById(@PathVariable String id) {
        return cinemaService.getById(id);
    }

    @PostMapping
    public ResponseEntity<CinemaResponse> create(@Valid @RequestBody CinemaRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(cinemaService.create(request));
    }

    @PostMapping("/{id}/clone")
    public CloneCinemaResponse cloneFrom(@PathVariable String id, @Valid @RequestBody CloneCinemaRequest request) {
        return cinemaCloneService.cloneInto(id, request);
    }

    @PutMapping("/{id}")
    public CinemaResponse update(@PathVariable String id, @Valid @RequestBody CinemaRequest request) {
        return cinemaService.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id) {
        cinemaService.deactivate(id);
        return ResponseEntity.noContent().build();
    }
}
