package com.movie.notification_service.messaging;

import com.movie.notification_service.service.TicketMailService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationListener {

    private final TicketMailService mailService;

    @RabbitListener(queues = Messaging.TICKET_EMAIL_QUEUE)
    public void onBookingConfirmed(BookingEvent event) {
        log.info("EVENT_IN type={} bookingId={} txnRef={}", event.type(), event.bookingId(), event.txnRef());
        mailService.sendTicket(event);
    }

    @RabbitListener(queues = Messaging.REFUND_EMAIL_QUEUE)
    public void onRefunded(PaymentEvent event) {
        log.info("EVENT_IN type={} bookingId={} txnRef={}", event.type(), event.bookingId(), event.txnRef());
        mailService.sendRefund(event);
    }
}
