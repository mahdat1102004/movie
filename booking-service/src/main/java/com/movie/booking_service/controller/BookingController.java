package com.movie.booking_service.controller;

import com.movie.booking_service.dto.BookingResponse;
import com.movie.booking_service.dto.CancelBookingRequest;
import com.movie.booking_service.dto.HoldSeatsRequest;
import com.movie.booking_service.dto.ShowtimeSeatMapResponse;
import com.movie.booking_service.service.BookingCommands;
import com.movie.booking_service.service.BookingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/booking")
@RequiredArgsConstructor
public class BookingController {

    private final BookingService bookingService;
    private final BookingCommands bookingCommands;

    @GetMapping("/showtimes/{showtimeId}/seats")
    public ShowtimeSeatMapResponse seatMap(@PathVariable String showtimeId) {
        return bookingService.seatMap(showtimeId);
    }

    @PostMapping("/hold")
    public ResponseEntity<BookingResponse> hold(@RequestHeader("X-User-Id") String userId,
                                                @RequestHeader(value = "X-User-Name", required = false) String userName,
                                                @Valid @RequestBody HoldSeatsRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(bookingCommands.hold(userId, userName, request));
    }

    @GetMapping("/my-bookings")
    public List<BookingResponse> myBookings(@RequestHeader("X-User-Id") String userId) {
        return bookingService.myBookings(userId);
    }

    @GetMapping("/{bookingId}")
    public BookingResponse get(@RequestHeader("X-User-Id") String userId, @PathVariable String bookingId) {
        return bookingService.get(userId, bookingId);
    }

    @PostMapping("/{bookingId}/payment/start")
    public BookingResponse startPayment(@RequestHeader("X-User-Id") String userId, @PathVariable String bookingId) {
        return bookingService.startPayment(userId, bookingId);
    }

    @PutMapping("/{bookingId}/cancel")
    public BookingResponse cancel(@RequestHeader("X-User-Id") String userId,
                                  @PathVariable String bookingId,
                                  @RequestBody(required = false) CancelBookingRequest request) {
        return bookingCommands.cancel(userId, bookingId, request == null ? null : request.reason());
    }
}
