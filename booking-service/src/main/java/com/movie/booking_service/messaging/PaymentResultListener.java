package com.movie.booking_service.messaging;

import com.movie.booking_service.service.PaymentResultHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentResultListener {

    private final PaymentResultHandler handler;

    @RabbitListener(queues = Messaging.PAYMENT_RESULT_QUEUE)
    public void onPaymentEvent(PaymentEvent event) {
        log.info("EVENT_IN type={} bookingId={} txnRef={} source={}", event.type(), event.bookingId(), event.txnRef(), event.source());
        switch (event.type()) {
            case Messaging.PAYMENT_SUCCEEDED -> handler.onPaymentSucceeded(event);
            case Messaging.PAYMENT_FAILED -> handler.onPaymentFailed(event);
            case Messaging.PAYMENT_REFUNDED -> handler.onRefunded(event);
            default -> log.warn("Bỏ qua sự kiện lạ {}", event.type());
        }
    }
}
