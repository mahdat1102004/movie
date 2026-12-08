package com.movie.booking_service.service;

import com.movie.booking_service.dto.BookingResponse;
import com.movie.booking_service.dto.HoldSeatsRequest;
import com.movie.booking_service.exception.ConflictException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class BookingCommands {
    private static final int ATTEMPTS = 3;

    private final BookingService bookingService;
    private final PaymentResultHandler paymentResultHandler;

    public BookingResponse cancel(String userId, String bookingId, String reason) {
        BookingResponse response = bookingService.cancel(userId, bookingId, reason);
        if (response.cancelledAt() != null && "PENDING".equals(response.refundStatus())) {
            paymentResultHandler.customerCancelled(bookingId);
        }
        return response;
    }

    public BookingResponse hold(String userId, String userName, HoldSeatsRequest request) {
        for (int attempt = 1; ; attempt++) {
            try {
                return bookingService.hold(userId, userName, request);
            } catch (PessimisticLockingFailureException e) {
                if (attempt >= ATTEMPTS) {
                    throw new ConflictException("Hệ thống đang đông, ghế bạn chọn đang bị tranh chấp, vui lòng thử lại");
                }
                log.warn("Giữ ghế bị khóa chéo, thử lại lần {}: {}", attempt + 1, e.getMessage());
                try {
                    Thread.sleep(25L * attempt);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw e;
                }
            }
        }
    }
}
