package com.movie.payment_service.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.movie.payment_service.entity.*;
import com.movie.payment_service.repository.IncidentRepository;
import com.movie.payment_service.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class IncidentService {

    public static final String SYSTEM = "Hệ thống";

    private final IncidentRepository incidentRepository;
    private final PaymentRepository paymentRepository;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    @Transactional
    public Incident open(IncidentType type, Payment payment, String error, String title) {
        String txnRef = payment == null ? null : payment.getTxnRef();
        String bookingId = payment == null ? null : payment.getBookingId();
        List<Incident> existing = incidentRepository.findOpen(type, txnRef, bookingId);
        LocalDateTime now = LocalDateTime.now(clock);
        if (!existing.isEmpty()) {
            Incident incident = existing.get(0);
            incident.setOccurrences(incident.getOccurrences() + 1);
            incident.setErrorMessage(error);
            incident.setUpdatedAt(now);
            return incidentRepository.save(incident);
        }
        Incident incident = Incident.builder()
                .type(type)
                .status(IncidentStatus.OPEN)
                .title(title == null ? type.label() : title)
                .bookingId(bookingId)
                .txnRef(txnRef)
                .userId(payment == null ? null : payment.getUserId())
                .userName(payment == null ? null : payment.getUserName())
                .amount(payment == null ? null : payment.getAmount())
                .createdAt(now)
                .updatedAt(now)
                .build();
        incident.setErrorMessage(error);
        addAction(incident, "CREATED", SYSTEM, null, true, error);
        Incident saved = incidentRepository.save(incident);
        log.warn("INCIDENT_OPEN id={} type={} bookingId={} txnRef={} error={}", saved.getId(), type, bookingId, txnRef, error);
        return saved;
    }

    @Transactional
    public Incident fromDeadLetter(Message message) {
        MessageProperties props = message.getMessageProperties();
        String body = new String(message.getBody(), StandardCharsets.UTF_8);
        String sourceQueue = header(props, "x-source-queue");
        String sourceService = header(props, "x-source-service");
        String routingKey = header(props, "x-original-routingKey");
        String error = header(props, "x-exception-message");
        String bookingId = null;
        String txnRef = null;
        try {
            JsonNode node = objectMapper.readTree(body);
            bookingId = text(node, "bookingId");
            txnRef = text(node, "txnRef");
        } catch (Exception ignored) {
        }
        Payment payment = txnRef == null ? null : paymentRepository.findByTxnRef(txnRef).orElse(null);
        if (payment == null && bookingId != null) {
            payment = paymentRepository.findByBookingIdOrderByCreatedAtDesc(bookingId).stream().findFirst().orElse(null);
        }
        LocalDateTime now = LocalDateTime.now(clock);
        Incident incident = Incident.builder()
                .type(IncidentType.DLQ_MESSAGE)
                .status(IncidentStatus.OPEN)
                .title(titleFor(sourceQueue, routingKey))
                .bookingId(bookingId)
                .txnRef(txnRef)
                .userId(payment == null ? null : payment.getUserId())
                .userName(payment == null ? null : payment.getUserName())
                .amount(payment == null ? null : payment.getAmount())
                .sourceService(sourceService)
                .sourceQueue(sourceQueue)
                .routingKey(routingKey)
                .payload(body)
                .createdAt(now)
                .updatedAt(now)
                .build();
        incident.setErrorMessage(error == null ? "Xử lý lỗi sau 3 lần thử" : error);
        addAction(incident, "CREATED", SYSTEM, null, true, "Tin nhắn vào hàng đợi lỗi " + props.getConsumerQueue() + " sau 3 lần thử");
        Incident saved = incidentRepository.save(incident);
        log.warn("INCIDENT_OPEN id={} type=DLQ_MESSAGE queue={} routingKey={} bookingId={} txnRef={} error={}", saved.getId(),
                sourceQueue, routingKey, bookingId, txnRef, error);
        return saved;
    }

    @Transactional
    public int resolveRelated(Collection<IncidentType> types, String txnRef, String bookingId, String actor, String note) {
        List<Incident> open = incidentRepository.findOpenRelated(types, txnRef, bookingId);
        open.forEach(i -> resolve(i, actor, note));
        return open.size();
    }

    @Transactional
    public Incident resolve(Incident incident, String actor, String note) {
        LocalDateTime now = LocalDateTime.now(clock);
        incident.setStatus(IncidentStatus.RESOLVED);
        incident.setResolvedAt(now);
        incident.setResolvedBy(actor);
        incident.setResolutionNote(note);
        incident.setUpdatedAt(now);
        addAction(incident, SYSTEM.equals(actor) ? "AUTO_RESOLVED" : "RESOLVED", actor, note, true, null);
        log.info("INCIDENT_RESOLVED id={} type={} bookingId={} actor={} note={}", incident.getId(), incident.getType(),
                incident.getBookingId(), actor, note);
        return incidentRepository.save(incident);
    }

    public void addAction(Incident incident, String action, String actor, String note, boolean success, String message) {
        incident.getActions().add(IncidentAction.builder()
                .incident(incident)
                .action(action)
                .actor(actor)
                .note(trim(note))
                .success(success)
                .message(trim(message))
                .createdAt(LocalDateTime.now(clock))
                .build());
    }

    private static String titleFor(String queue, String routingKey) {
        if (queue == null) return "Tin nhắn xử lý lỗi";
        return switch (queue) {
            case "notification.ticket-email" -> "Gửi email vé thất bại";
            case "notification.refund-email" -> "Gửi email hoàn tiền thất bại";
            case "booking.payment-result" -> "Không cập nhật được đơn sau thanh toán";
            case "payment.booking-events" -> "Không xử lý được sự kiện đơn vé";
            default -> "Tin nhắn lỗi ở " + queue + (routingKey == null ? "" : " (" + routingKey + ")");
        };
    }

    private static String header(MessageProperties props, String name) {
        Object v = props.getHeaders().get(name);
        return v == null ? null : String.valueOf(v);
    }

    private static String text(JsonNode node, String field) {
        return node != null && node.hasNonNull(field) ? node.get(field).asText() : null;
    }

    private static String trim(String s) {
        return s == null || s.length() <= 1000 ? s : s.substring(0, 1000);
    }
}
