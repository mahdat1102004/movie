package com.movie.booking_service.messaging;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class BookingEventPublisher {

    private final RabbitTemplate rabbitTemplate;

    public void publish(BookingEvent event) {
        rabbitTemplate.convertAndSend(Messaging.BOOKING_EXCHANGE, event.type(), event);
        log.info("EVENT_OUT type={} bookingId={} txnRef={} kind={}", event.type(), event.bookingId(), event.txnRef(), event.kind());
    }
}
