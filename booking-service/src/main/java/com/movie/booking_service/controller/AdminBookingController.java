package com.movie.booking_service.controller;

import com.movie.booking_service.dto.AdminAnalyticsResponse;
import com.movie.booking_service.dto.AdminBookingResponse;
import com.movie.booking_service.dto.AdminBreakdownResponse;
import com.movie.booking_service.dto.AdminStatsResponse;
import com.movie.booking_service.dto.PageResponse;
import com.movie.booking_service.entity.BookingStatus;
import com.movie.booking_service.service.AdminBookingService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1/booking/admin")
@RequiredArgsConstructor
public class AdminBookingController {
    private final AdminBookingService adminBookingService;

    @GetMapping("/stats")
    public AdminStatsResponse stats(@RequestParam(required = false)
                                    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                    @RequestParam(required = false)
                                    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return adminBookingService.stats(from, to);
    }

    @GetMapping("/analytics")
    public AdminAnalyticsResponse analytics(@RequestParam(required = false)
                                            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                            @RequestParam(required = false)
                                            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return adminBookingService.analytics(from, to);
    }

    @GetMapping("/breakdown")
    public AdminBreakdownResponse breakdown(@RequestParam(required = false)
                                            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                            @RequestParam(required = false)
                                            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return adminBookingService.breakdown(from, to);
    }

    @GetMapping("/bookings")
    public PageResponse<AdminBookingResponse> bookings(@RequestParam(required = false) BookingStatus status,
                                                       @RequestParam(required = false) String keyword,
                                                       @RequestParam(defaultValue = "0") int page,
                                                       @RequestParam(defaultValue = "20") int size) {
        return adminBookingService.bookings(status, keyword, page, size);
    }
}
