package com.movie.catalog_service.controller;

import com.movie.catalog_service.dto.request.RoomRequest;
import com.movie.catalog_service.dto.response.RoomResponse;
import com.movie.catalog_service.dto.response.SeatMapResponse;
import com.movie.catalog_service.exception.BadRequestException;
import com.movie.catalog_service.service.RoomService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/catalog/rooms")
@RequiredArgsConstructor
public class RoomController {

    private final RoomService roomService;

    @GetMapping("/cinema/{cinemaId}")
    public List<RoomResponse> listByCinema(@PathVariable String cinemaId) {
        return roomService.listByCinema(cinemaId);
    }

    @GetMapping("/{id}")
    public RoomResponse getById(@PathVariable String id) {
        return roomService.getById(id);
    }

    /** Sơ đồ ghế của phòng (dùng ở trang chọn ghế — Ngày 3) */
    @GetMapping("/{id}/seats")
    public SeatMapResponse seatMap(@PathVariable String id) {
        return roomService.getSeatMap(id);
    }

    @PostMapping
    public ResponseEntity<RoomResponse> create(@Valid @RequestBody RoomRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(roomService.create(request));
    }

    /** Body: {"name": "Phòng 5"} */
    @PatchMapping("/{id}")
    public RoomResponse rename(@PathVariable String id, @RequestBody Map<String, String> body) {
        String name = body.get("name");
        if (!StringUtils.hasText(name)) throw new BadRequestException("Tên phòng không được để trống");
        return roomService.rename(id, name);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id) {
        roomService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
