package com.movie.payment_service.messaging;

import com.movie.payment_service.service.IncidentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class DeadLetterListener {

    private final IncidentService incidentService;

    @RabbitListener(queues = {Messaging.DEAD_LETTER_QUEUE, Messaging.BOOKING_DLQ, Messaging.NOTIFICATION_DLQ},
            containerFactory = "deadLetterContainerFactory")
    public void onDeadLetter(Message message) {
        try {
            incidentService.fromDeadLetter(message);
        } catch (RuntimeException e) {
            log.error("PAYMENT_ERROR kind=dlq-incident queue={} error={}", message.getMessageProperties().getConsumerQueue(), e.getMessage());
        }
    }
}
