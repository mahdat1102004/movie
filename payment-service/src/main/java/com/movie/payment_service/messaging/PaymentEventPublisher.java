package com.movie.payment_service.messaging;

import com.movie.payment_service.entity.Payment;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentEventPublisher {

    private final RabbitTemplate rabbitTemplate;

    public void publishAfterCommit(String type, Payment payment, String source, String reason) {
        PaymentEvent event = new PaymentEvent(UUID.randomUUID().toString(), type, payment.getId(), payment.getTxnRef(),
                payment.getBookingId(), payment.getUserId(), payment.getAmount(), payment.getTransactionNo(),
                payment.getBankCode(), source, reason, OffsetDateTime.now().toString());
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    send(event);
                }
            });
        } else {
            send(event);
        }
    }

    public void send(PaymentEvent event) {
        try {
            rabbitTemplate.convertAndSend(Messaging.PAYMENT_EXCHANGE, event.type(), event);
            log.info("EVENT_OUT type={} bookingId={} txnRef={} source={}", event.type(), event.bookingId(), event.txnRef(), event.source());
        } catch (RuntimeException e) {
            log.error("PAYMENT_ERROR kind=publish type={} bookingId={} txnRef={} error={}", event.type(), event.bookingId(),
                    event.txnRef(), e.getMessage());
        }
    }

    public void resendRaw(String queue, String body) {
        MessageProperties props = new MessageProperties();
        props.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        props.setContentEncoding("UTF-8");
        rabbitTemplate.send("", queue, new Message(body.getBytes(StandardCharsets.UTF_8), props));
        log.info("EVENT_RESEND queue={}", queue);
    }
}
