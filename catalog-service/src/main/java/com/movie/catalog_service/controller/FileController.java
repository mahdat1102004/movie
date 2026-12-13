package com.movie.catalog_service.controller;

import com.movie.catalog_service.service.PosterStorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.Duration;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/catalog/files")
@RequiredArgsConstructor
public class FileController {
    private final PosterStorageService posterStorageService;

    @PostMapping(value = "/posters", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, String>> uploadPoster(@RequestParam("file") MultipartFile file) {
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("url", posterStorageService.store(file)));
    }

    @GetMapping("/posters/{name}")
    public ResponseEntity<Resource> poster(@PathVariable String name) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(posterStorageService.contentType(name)))
                .cacheControl(CacheControl.maxAge(Duration.ofDays(30)).cachePublic())
                .body(posterStorageService.load(name));
    }
}
