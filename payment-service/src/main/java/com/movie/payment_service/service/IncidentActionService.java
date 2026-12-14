package com.movie.payment_service.service;

import com.movie.payment_service.client.BookingClient;
import com.movie.payment_service.dto.IncidentResponse;
import com.movie.payment_service.dto.PageResponse;
import com.movie.payment_service.dto.PaymentResponse;
import com.movie.payment_service.entity.*;
import com.movie.payment_service.exception.BadRequestException;
import com.movie.payment_service.exception.NotFoundException;
import com.movie.payment_service.messaging.Messaging;
import com.movie.payment_service.messaging.PaymentEventPublisher;
import com.movie.payment_service.repository.IncidentRepository;
import com.movie.payment_service.repository.PaymentRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
public class IncidentActionService {

    private final IncidentRepository incidentRepository;
    private final PaymentRepository paymentRepository;
    private final IncidentService incidentService;
    private final RefundService refundService;
    private final BookingClient bookingClient;
    private final PaymentEventPublisher publisher;
    private final TransactionTemplate tx;
    private final Clock clock;

    public IncidentActionService(IncidentRepository incidentRepository, PaymentRepository paymentRepository,
                                 IncidentService incidentService, RefundService refundService, BookingClient bookingClient,
                                 PaymentEventPublisher publisher, PlatformTransactionManager transactionManager, Clock clock) {
        this.incidentRepository = incidentRepository;
        this.paymentRepository = paymentRepository;
        this.incidentService = incidentService;
        this.refundService = refundService;
        this.bookingClient = bookingClient;
        this.publisher = publisher;
        this.tx = new TransactionTemplate(transactionManager);
        this.clock = clock;
    }

    public PageResponse<IncidentResponse> search(String status, String type, String keyword, int page, int size) {
        IncidentStatus s = status == null || status.isBlank() || "ALL".equalsIgnoreCase(status) ? null : IncidentStatus.valueOf(status.toUpperCase());
        IncidentType t = type == null || type.isBlank() ? null : IncidentType.valueOf(type.toUpperCase());
        String k = keyword == null || keyword.isBlank() ? null : keyword.trim();
        var pageable = PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 100), Sort.by(Sort.Direction.DESC, "createdAt", "id"));
        return tx.execute(st -> PageResponse.of(incidentRepository.search(s, t, k, pageable), IncidentResponse::summary));
    }

    public long openCount() {
        return incidentRepository.countByStatus(IncidentStatus.OPEN);
    }

    public IncidentResponse detail(Long id) {
        return tx.execute(st -> toDetail(load(id)));
    }

    public IncidentResponse act(Long id, String action, String note, String actor) {
        String who = actor == null || actor.isBlank() ? "admin" : actor;
        Incident incident = tx.execute(st -> load(id));
        if (incident.getStatus() == IncidentStatus.RESOLVED && !"NOTE".equals(action)) {
            throw new BadRequestException("Sự cố đã được xử lý, chỉ có thể thêm ghi chú");
        }
        if (!"NOTE".equals(action) && !availableActions(incident, payment(incident)).contains(action)) {
            throw new BadRequestException("Hành động này không áp dụng cho loại sự cố " + incident.getType().label());
        }
        boolean success;
        String message;
        try {
            switch (action) {
                case "RETRY" -> {
                    message = retry(incident, who);
                    success = true;
                }
                case "CONFIRM_MANUAL" -> {
                    message = confirmManually(incident, who);
                    success = true;
                }
                case "REFUND" -> {
                    Payment p = payment(incident);
                    if (p == null) throw new BadRequestException("Sự cố không gắn với giao dịch nào để hoàn tiền");
                    RefundService.Outcome outcome = refundService.refund(p.getId(), "ADMIN", note == null || note.isBlank()
                            ? "Admin hoàn tiền từ sự cố #" + id : note, who);
                    success = outcome.success();
                    message = outcome.message();
                }
                case "CLOSE" -> {
                    if (note == null || note.isBlank()) throw new BadRequestException("Đóng sự cố cần ghi chú lý do");
                    success = true;
                    message = "Đã đóng sự cố";
                }
                case "NOTE" -> {
                    if (note == null || note.isBlank()) throw new BadRequestException("Ghi chú đang trống");
                    success = true;
                    message = null;
                }
                default -> throw new BadRequestException("Hành động không hợp lệ");
            }
        } catch (BadRequestException e) {
            throw e;
        } catch (RuntimeException e) {
            success = false;
            message = e.getMessage();
        }
        boolean ok = success;
        String msg = message;
        log.info("INCIDENT_ACTION id={} action={} actor={} success={} bookingId={} message={}", id, action, who, ok,
                incident.getBookingId(), msg);
        return tx.execute(st -> {
            Incident fresh = load(id);
            incidentService.addAction(fresh, action, who, note, ok, msg);
            fresh.setUpdatedAt(LocalDateTime.now(clock));
            if (ok && !"NOTE".equals(action) && fresh.getStatus() == IncidentStatus.OPEN) {
                incidentService.resolve(fresh, who, note == null || note.isBlank() ? msg : note);
            } else {
                incidentRepository.save(fresh);
            }
            return toDetail(fresh);
        });
    }

    private String retry(Incident incident, String actor) {
        if (incident.getType() == IncidentType.DLQ_MESSAGE) {
            if (incident.getSourceQueue() == null || incident.getPayload() == null) {
                throw new BadRequestException("Không còn đủ thông tin tin nhắn để gửi lại");
            }
            publisher.resendRaw(incident.getSourceQueue(), incident.getPayload());
            return "Đã gửi lại tin nhắn vào hàng đợi " + incident.getSourceQueue();
        }
        Payment p = payment(incident);
        if (p == null) throw new BadRequestException("Sự cố không gắn với giao dịch nào");
        if (incident.getType() == IncidentType.STUCK_ORDER) {
            publisher.send(new com.movie.payment_service.messaging.PaymentEvent(java.util.UUID.randomUUID().toString(),
                    Messaging.PAYMENT_SUCCEEDED, p.getId(), p.getTxnRef(), p.getBookingId(), p.getUserId(), p.getAmount(),
                    p.getTransactionNo(), p.getBankCode(), "ADMIN_RETRY", null, java.time.OffsetDateTime.now().toString()));
            return "Đã gửi lại sự kiện thanh toán thành công cho booking-service";
        }
        RefundService.Outcome outcome = refundService.refund(p.getId(), null, null, actor);
        if (!outcome.success()) throw new IllegalStateException(outcome.message());
        return outcome.message();
    }

    private String confirmManually(Incident incident, String actor) {
        if (incident.getBookingId() == null) throw new BadRequestException("Sự cố không gắn với đơn vé nào");
        Payment p = payment(incident);
        if (p != null && p.getStatus() == PaymentStatus.REFUNDED) {
            throw new BadRequestException("Giao dịch đã hoàn tiền cho khách, không xác nhận vé được nữa");
        }
        var booking = bookingClient.manualConfirm(incident.getBookingId(), p == null ? incident.getTxnRef() : p.getTxnRef(), actor);
        if (p != null) {
            tx.executeWithoutResult(st -> {
                Payment fresh = paymentRepository.findById(p.getId()).orElseThrow();
                LocalDateTime now = LocalDateTime.now(clock);
                fresh.setStatus(PaymentStatus.SUCCESS);
                fresh.setBookingConfirmedAt(now);
                fresh.setRefundKind(null);
                fresh.setRefundReason(null);
                fresh.setUpdatedAt(now);
                paymentRepository.save(fresh);
            });
        }
        return "Đã xác nhận vé thủ công, đơn " + booking.id().substring(0, 8) + " ở trạng thái " + booking.status();
    }

    private IncidentResponse toDetail(Incident incident) {
        Payment p = payment(incident);
        incident.getActions().size();
        return IncidentResponse.of(incident, incident.getStatus() == IncidentStatus.OPEN ? availableActions(incident, p) : List.of("NOTE"),
                p == null ? null : PaymentResponse.from(p), true);
    }

    private List<String> availableActions(Incident incident, Payment p) {
        List<String> actions = new ArrayList<>();
        boolean charged = p != null && (p.getStatus() == PaymentStatus.SUCCESS || p.getStatus() == PaymentStatus.REFUND_FAILED
                || p.getStatus() == PaymentStatus.REFUND_PENDING);
        switch (incident.getType()) {
            case DLQ_MESSAGE -> actions.add("RETRY");
            case REFUND_FAILED, STUCK_ORDER -> actions.add("RETRY");
            default -> {
            }
        }
        if (charged && incident.getBookingId() != null) actions.add("CONFIRM_MANUAL");
        if (charged) actions.add("REFUND");
        actions.add("CLOSE");
        actions.add("NOTE");
        return actions;
    }

    private Payment payment(Incident incident) {
        if (incident.getTxnRef() != null) {
            Payment p = paymentRepository.findByTxnRef(incident.getTxnRef()).orElse(null);
            if (p != null) return p;
        }
        if (incident.getBookingId() != null) {
            return paymentRepository.findByBookingIdOrderByCreatedAtDesc(incident.getBookingId()).stream().findFirst().orElse(null);
        }
        return null;
    }

    private Incident load(Long id) {
        Incident incident = incidentRepository.findById(id).orElseThrow(() -> new NotFoundException("Không tìm thấy sự cố #" + id));
        incident.getActions().size();
        return incident;
    }
}
