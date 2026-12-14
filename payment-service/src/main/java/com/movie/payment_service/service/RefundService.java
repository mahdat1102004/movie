package com.movie.payment_service.service;

import com.movie.payment_service.entity.IncidentType;
import com.movie.payment_service.entity.Payment;
import com.movie.payment_service.entity.PaymentStatus;
import com.movie.payment_service.exception.NotFoundException;
import com.movie.payment_service.messaging.BookingEvent;
import com.movie.payment_service.messaging.Messaging;
import com.movie.payment_service.messaging.PaymentEventPublisher;
import com.movie.payment_service.repository.PaymentRepository;
import com.movie.payment_service.vnpay.VnpayGateway;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
public class RefundService {

    public static final String KIND_SEAT_RELEASED = "SEAT_RELEASED";

    private final PaymentRepository paymentRepository;
    private final VnpayGateway gateway;
    private final PaymentEventPublisher publisher;
    private final IncidentService incidentService;
    private final TransactionTemplate tx;
    private final Clock clock;

    public RefundService(PaymentRepository paymentRepository, VnpayGateway gateway, PaymentEventPublisher publisher,
                         IncidentService incidentService, PlatformTransactionManager transactionManager, Clock clock) {
        this.paymentRepository = paymentRepository;
        this.gateway = gateway;
        this.publisher = publisher;
        this.incidentService = incidentService;
        this.tx = new TransactionTemplate(transactionManager);
        this.clock = clock;
    }

    public void onRefundRequested(BookingEvent event) {
        Payment payment = event.txnRef() == null ? null : paymentRepository.findByTxnRef(event.txnRef()).orElse(null);
        if (payment == null) {
            payment = paymentRepository.findByBookingIdOrderByCreatedAtDesc(event.bookingId()).stream()
                    .filter(p -> p.getStatus() == PaymentStatus.SUCCESS || p.getStatus() == PaymentStatus.REFUND_FAILED)
                    .findFirst().orElse(null);
        }
        if (payment == null) {
            throw new NotFoundException("Không tìm thấy giao dịch đã trả cho đơn " + event.bookingId() + " để hoàn tiền");
        }
        if (payment.getStatus() == PaymentStatus.REFUNDED || payment.getStatus() == PaymentStatus.REFUND_PENDING) {
            log.info("Bỏ qua yêu cầu hoàn tiền trùng bookingId={} txnRef={}", event.bookingId(), payment.getTxnRef());
            return;
        }
        if (KIND_SEAT_RELEASED.equals(event.kind())) {
            Payment p = payment;
            tx.executeWithoutResult(s -> incidentService.open(IncidentType.CHARGED_NO_SEAT, p, event.reason(), null));
        }
        refund(payment.getId(), event.kind(), event.reason(), IncidentService.SYSTEM);
    }

    public Outcome refund(String paymentId, String kind, String reason, String actor) {
        Payment prepared = tx.execute(s -> {
            Payment p = paymentRepository.findById(paymentId).orElseThrow(() -> new NotFoundException("Không tìm thấy giao dịch"));
            if (p.getStatus() == PaymentStatus.REFUNDED) return null;
            if (p.getStatus() != PaymentStatus.SUCCESS && p.getStatus() != PaymentStatus.REFUND_PENDING
                    && p.getStatus() != PaymentStatus.REFUND_FAILED) {
                throw new IllegalStateException("Giao dịch chưa trừ tiền (" + p.getStatus() + "), không cần hoàn");
            }
            LocalDateTime now = LocalDateTime.now(clock);
            p.setStatus(PaymentStatus.REFUND_PENDING);
            if (kind != null) p.setRefundKind(kind);
            if (reason != null) p.setRefundReason(reason);
            p.setRefundRequestedAt(now);
            p.setRefundAttempts(p.getRefundAttempts() + 1);
            p.setUpdatedAt(now);
            return paymentRepository.save(p);
        });
        if (prepared == null) return new Outcome(true, "Giao dịch đã được hoàn tiền trước đó");

        VnpayGateway.RefundResult result = gateway.refund(prepared, actor, reason);

        return tx.execute(s -> {
            Payment p = paymentRepository.findById(paymentId).orElseThrow();
            LocalDateTime now = LocalDateTime.now(clock);
            p.setUpdatedAt(now);
            if (result.success()) {
                p.setStatus(PaymentStatus.REFUNDED);
                p.setRefundedAt(now);
                p.setRefundTransactionNo(result.transactionNo());
                p.setLastError(null);
                paymentRepository.save(p);
                publisher.publishAfterCommit(Messaging.PAYMENT_REFUNDED, p, actor, p.getRefundReason());
                incidentService.resolveRelated(List.of(IncidentType.CHARGED_NO_SEAT, IncidentType.REFUND_FAILED, IncidentType.STUCK_ORDER),
                        p.getTxnRef(), p.getBookingId(), actor, "Đã hoàn " + p.getAmount() + "đ cho khách");
                log.info("REFUND_DONE bookingId={} txnRef={} amount={} attempt={} actor={}", p.getBookingId(), p.getTxnRef(),
                        p.getAmount(), p.getRefundAttempts(), actor);
                return new Outcome(true, "Đã hoàn tiền thành công");
            }
            String error = gateway.name() + " từ chối hoàn tiền (mã " + result.responseCode() + "): " + result.message();
            p.setStatus(PaymentStatus.REFUND_FAILED);
            p.setLastError(error);
            paymentRepository.save(p);
            log.error("PAYMENT_ERROR kind=refund bookingId={} txnRef={} attempt={} code={} error={}", p.getBookingId(),
                    p.getTxnRef(), p.getRefundAttempts(), result.responseCode(), result.message());
            incidentService.open(IncidentType.REFUND_FAILED, p, error + " (lần " + p.getRefundAttempts() + ")", null);
            return new Outcome(false, error);
        });
    }

    public record Outcome(boolean success, String message) {
    }
}
