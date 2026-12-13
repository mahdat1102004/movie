package com.movie.booking_service.scheduler;

import com.movie.booking_service.service.BookingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class BookingExpiryJob {

    private final BookingService bookingService;

    @Scheduled(fixedDelayString = "${app.booking.expiry-check-ms:30000}", initialDelay = 10000)
    public void expireOverdueBookings() {
        try {
            int count = bookingService.expireOverdue();
            if (count > 0) log.info("Đã hủy {} đơn giữ ghế quá hạn", count);
        } catch (RuntimeException e) {
            log.warn("Lỗi khi dọn đơn giữ ghế quá hạn: {}", e.getMessage());
        }
    }
}
