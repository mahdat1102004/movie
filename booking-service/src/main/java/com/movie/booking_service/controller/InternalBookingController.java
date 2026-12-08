package com.movie.booking_service.controller;

import com.movie.booking_service.dto.InternalBookingResponse;
import com.movie.booking_service.dto.InternalPaymentStartRequest;
import com.movie.booking_service.dto.ManualConfirmRequest;
import com.movie.booking_service.service.BookingService;
import com.movie.booking_service.service.PaymentResultHandler;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/internal/bookings")
@RequiredArgsConstructor
public class InternalBookingController {

    private final BookingService bookingService;
    private final PaymentResultHandler paymentResultHandler;

    @GetMapping("/{bookingId}")
    public InternalBookingResponse get(@PathVariable String bookingId) {
        return InternalBookingResponse.from(bookingService.find(bookingId));
    }

    @PostMapping("/{bookingId}/payment-start")
    public InternalBookingResponse startPayment(@PathVariable String bookingId,
                                                @Valid @RequestBody InternalPaymentStartRequest request) {
        bookingService.startPayment(request.userId(), bookingId, request.txnRef());
        return InternalBookingResponse.from(bookingService.find(bookingId));
    }

    @PostMapping("/{bookingId}/manual-confirm")
    public InternalBookingResponse manualConfirm(@PathVariable String bookingId,
                                                 @Valid @RequestBody ManualConfirmRequest request) {
        return InternalBookingResponse.from(paymentResultHandler.manualConfirm(bookingId, request.txnRef(), request.actor()));
    }
}
