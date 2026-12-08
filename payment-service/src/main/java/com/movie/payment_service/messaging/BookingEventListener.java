package com.movie.payment_service.messaging;

import com.movie.payment_service.service.PaymentService;
import com.movie.payment_service.service.RefundService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class BookingEventListener {

    private final PaymentService paymentService;
    private final RefundService refundService;

    @RabbitListener(queues = Messaging.BOOKING_EVENTS_QUEUE)
    public void onBookingEvent(BookingEvent event) {
        log.info("EVENT_IN type={} bookingId={} txnRef={} kind={}", event.type(), event.bookingId(), event.txnRef(), event.kind());
        switch (event.type()) {
            case Messaging.BOOKING_CONFIRMED -> paymentService.markBookingConfirmed(event.bookingId(), event.txnRef());
            case Messaging.BOOKING_REFUND_REQUESTED -> refundService.onRefundRequested(event);
            default -> log.warn("Bỏ qua sự kiện lạ {}", event.type());
        }
    }
}
