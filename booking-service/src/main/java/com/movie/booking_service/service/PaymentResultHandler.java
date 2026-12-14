package com.movie.booking_service.service;

import com.movie.booking_service.entity.Booking;
import com.movie.booking_service.messaging.BookingEventPublisher;
import com.movie.booking_service.messaging.BookingEvents;
import com.movie.booking_service.messaging.Messaging;
import com.movie.booking_service.messaging.PaymentEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentResultHandler {

    public static final String KIND_SEAT_RELEASED = "SEAT_RELEASED";
    public static final String KIND_CUSTOMER_CANCEL = "CUSTOMER_CANCEL";

    private final BookingService bookingService;
    private final BookingEventPublisher publisher;

    public void onPaymentSucceeded(PaymentEvent event) {
        BookingService.PaymentApplyResult result = bookingService.applyPaymentSuccess(
                event.bookingId(), event.txnRef(), event.transactionNo(), event.source());
        switch (result.outcome()) {
            case CONFIRMED, ALREADY_CONFIRMED -> publisher.publish(
                    BookingEvents.of(Messaging.BOOKING_CONFIRMED, result.booking(), result.outcome().name(), null));
            case NEEDS_REFUND -> {
                Booking b = result.booking();
                publisher.publish(BookingEvents.withTxn(BookingEvents.of(Messaging.BOOKING_REFUND_REQUESTED, b,
                        KIND_SEAT_RELEASED, result.reason()), event.txnRef()));
            }
            case IGNORED -> log.info("Booking {} bỏ qua sự kiện trùng txnRef={}", event.bookingId(), event.txnRef());
        }
    }

    public void onPaymentFailed(PaymentEvent event) {
        bookingService.applyPaymentFailure(event.bookingId(), event.txnRef(), event.reason());
    }

    public void onRefunded(PaymentEvent event) {
        bookingService.applyRefunded(event.bookingId(), event.txnRef());
    }

    public void customerCancelled(String bookingId) {
        Booking b = bookingService.find(bookingId);
        publisher.publish(BookingEvents.of(Messaging.BOOKING_REFUND_REQUESTED, b, KIND_CUSTOMER_CANCEL, b.getCancelReason()));
    }

    public Booking manualConfirm(String bookingId, String txnRef, String actor) {
        Booking b = bookingService.manualConfirm(bookingId, txnRef, actor);
        publisher.publish(BookingEvents.of(Messaging.BOOKING_CONFIRMED, b, "MANUAL", null));
        return b;
    }
}
