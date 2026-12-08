package com.movie.payment_service.service;

import com.movie.payment_service.config.ReconcileProperties;
import com.movie.payment_service.dto.PageResponse;
import com.movie.payment_service.dto.ReconcileRunResponse;
import com.movie.payment_service.entity.*;
import com.movie.payment_service.exception.ConflictException;
import com.movie.payment_service.exception.NotFoundException;
import com.movie.payment_service.messaging.Messaging;
import com.movie.payment_service.messaging.PaymentEvent;
import com.movie.payment_service.messaging.PaymentEventPublisher;
import com.movie.payment_service.repository.PaymentRepository;
import com.movie.payment_service.repository.ReconcileRunRepository;
import com.movie.payment_service.vnpay.VnpayGateway;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

@Slf4j
@Service
public class ReconcileService {

    private final PaymentRepository paymentRepository;
    private final ReconcileRunRepository runRepository;
    private final PaymentService paymentService;
    private final RefundService refundService;
    private final IncidentService incidentService;
    private final PaymentEventPublisher publisher;
    private final VnpayGateway gateway;
    private final ReconcileProperties props;
    private final TransactionTemplate tx;
    private final Clock clock;
    private final AtomicBoolean running = new AtomicBoolean(false);

    public ReconcileService(PaymentRepository paymentRepository, ReconcileRunRepository runRepository,
                            PaymentService paymentService, RefundService refundService, IncidentService incidentService,
                            PaymentEventPublisher publisher, VnpayGateway gateway, ReconcileProperties props,
                            PlatformTransactionManager transactionManager, Clock clock) {
        this.paymentRepository = paymentRepository;
        this.runRepository = runRepository;
        this.paymentService = paymentService;
        this.refundService = refundService;
        this.incidentService = incidentService;
        this.publisher = publisher;
        this.gateway = gateway;
        this.props = props;
        this.tx = new TransactionTemplate(transactionManager);
        this.clock = clock;
    }

    public ReconcileRunResponse run(String triggerBy) {
        if (!running.compareAndSet(false, true)) {
            throw new ConflictException("Job đối soát đang chạy, vui lòng đợi lượt này xong");
        }
        long started = System.currentTimeMillis();
        LocalDateTime now = LocalDateTime.now(clock);
        ReconcileRun run = ReconcileRun.builder().triggerBy(triggerBy).startedAt(now).build();
        List<ReconcileItem> items = new ArrayList<>();
        try {
            checkPending(now, run, items);
            checkStuck(now, run, items);
            retryRefunds(now, run, items);
        } finally {
            running.set(false);
        }
        run.setFinishedAt(LocalDateTime.now(clock));
        run.setDurationMs(System.currentTimeMillis() - started);
        items.forEach(i -> {
            i.setRun(run);
            run.getItems().add(i);
        });
        ReconcileRun saved = tx.execute(s -> runRepository.save(run));
        log.info("RECONCILE_RUN run={} trigger={} scanned={} confirmed={} cancelled={} republished={} refunded={} incidents={} errors={} durationMs={}",
                saved.getId(), triggerBy, run.getScanned(), run.getConfirmed(), run.getCancelled(), run.getRepublished(),
                run.getRefunded(), run.getIncidents(), run.getErrors(), run.getDurationMs());
        for (ReconcileItem i : saved.getItems()) {
            log.info("RECONCILE_ITEM run={} bookingId={} txnRef={} action={} detail={}", saved.getId(), i.getBookingId(),
                    i.getTxnRef(), i.getAction(), i.getDetail());
        }
        return ReconcileRunResponse.from(saved, true);
    }

    private void checkPending(LocalDateTime now, ReconcileRun run, List<ReconcileItem> items) {
        List<Payment> pending = paymentRepository.findByStatusAndCreatedAtBefore(PaymentStatus.PENDING,
                now.minusMinutes(props.minAgeMinutes()));
        for (Payment p : pending) {
            run.setScanned(run.getScanned() + 1);
            try {
                VnpayGateway.QueryResult q = gateway.query(p);
                if (!q.reachable()) {
                    run.setErrors(run.getErrors() + 1);
                    log.error("PAYMENT_ERROR kind=querydr bookingId={} txnRef={} error={}", p.getBookingId(), p.getTxnRef(), q.message());
                    items.add(item(p, "ERROR", "Không tra cứu được " + gateway.name() + ": " + q.message()));
                } else if (q.paid()) {
                    boolean changed = tx.execute(s -> paymentService.applySuccess(reload(p), "SePay".equals(gateway.name()) ? PaymentService.sepayRef(q.transactionNo()) : q.transactionNo(), q.bankCode(),
                            q.payDate(), q.responseCode(), q.transactionStatus(), "RECONCILE"));
                    if (changed) run.setConfirmed(run.getConfirmed() + 1);
                    items.add(item(p, "CONFIRMED", gateway.name() + " báo đã trả (mã GD " + q.transactionNo() + "), gửi xác nhận vé"));
                } else if (q.failed()) {
                    String reason = gateway.name() + " báo giao dịch không thành công (trạng thái " + q.transactionStatus() + ")";
                    tx.execute(s -> paymentService.applyFailure(reload(p), PaymentStatus.FAILED, q.responseCode(),
                            q.transactionStatus(), reason, "RECONCILE"));
                    run.setCancelled(run.getCancelled() + 1);
                    items.add(item(p, "CANCELLED", reason + ", hủy đơn và nhả ghế"));
                } else if (p.getExpiresAt() != null && now.isAfter(p.getExpiresAt().plusMinutes(props.expireGraceMinutes()))) {
                    String reason = q.notFound() ? "Quá hạn, khách chưa thanh toán trên " + gateway.name() : "Quá hạn, " + gateway.name() + " vẫn chưa có kết quả";
                    tx.execute(s -> paymentService.applyFailure(reload(p), PaymentStatus.EXPIRED, q.responseCode(),
                            q.transactionStatus(), reason, "RECONCILE"));
                    run.setCancelled(run.getCancelled() + 1);
                    items.add(item(p, "CANCELLED", reason + ", hủy đơn và nhả ghế"));
                } else {
                    items.add(item(p, "STILL_PENDING", "Khách đang thanh toán, hạn tới " + p.getExpiresAt()));
                }
            } catch (RuntimeException e) {
                run.setErrors(run.getErrors() + 1);
                log.error("PAYMENT_ERROR kind=reconcile bookingId={} txnRef={} error={}", p.getBookingId(), p.getTxnRef(), e.getMessage());
                items.add(item(p, "ERROR", e.getMessage()));
            }
        }
    }

    private void checkStuck(LocalDateTime now, ReconcileRun run, List<ReconcileItem> items) {
        List<Payment> stuck = paymentRepository.findByStatusAndBookingConfirmedAtIsNullAndPaidAtBefore(PaymentStatus.SUCCESS,
                now.minusMinutes(props.stuckMinutes()));
        for (Payment p : stuck) {
            run.setScanned(run.getScanned() + 1);
            try {
                if (p.getConfirmRepublishCount() < 1) {
                    tx.executeWithoutResult(s -> {
                        Payment fresh = reload(p);
                        fresh.setConfirmRepublishCount(fresh.getConfirmRepublishCount() + 1);
                        fresh.setUpdatedAt(LocalDateTime.now(clock));
                        paymentRepository.save(fresh);
                    });
                    publisher.send(new PaymentEvent(UUID.randomUUID().toString(), Messaging.PAYMENT_SUCCEEDED, p.getId(),
                            p.getTxnRef(), p.getBookingId(), p.getUserId(), p.getAmount(), p.getTransactionNo(),
                            p.getBankCode(), "RECONCILE", null, OffsetDateTime.now(clock).toString()));
                    run.setRepublished(run.getRepublished() + 1);
                    items.add(item(p, "REPUBLISHED", "Đã trả tiền " + minutesSince(p.getPaidAt(), now)
                            + " phút nhưng vé chưa xác nhận, gửi lại sự kiện"));
                } else {
                    tx.executeWithoutResult(s -> incidentService.open(IncidentType.STUCK_ORDER, p,
                            "Đã trả tiền " + minutesSince(p.getPaidAt(), now) + " phút nhưng booking-service chưa xác nhận vé", null));
                    run.setIncidents(run.getIncidents() + 1);
                    items.add(item(p, "INCIDENT", "Gửi lại vẫn chưa xác nhận, chuyển admin xử lý"));
                }
            } catch (RuntimeException e) {
                run.setErrors(run.getErrors() + 1);
                items.add(item(p, "ERROR", e.getMessage()));
            }
        }
    }

    private void retryRefunds(LocalDateTime now, ReconcileRun run, List<ReconcileItem> items) {
        List<Payment> retry = new ArrayList<>(paymentRepository.findByStatusAndRefundAttemptsLessThan(
                PaymentStatus.REFUND_FAILED, props.maxRefundAttempts()));
        retry.addAll(paymentRepository.findByStatusAndRefundRequestedAtBefore(PaymentStatus.REFUND_PENDING, now.minusMinutes(props.stuckMinutes())));
        for (Payment p : retry) {
            run.setScanned(run.getScanned() + 1);
            try {
                RefundService.Outcome outcome = refundService.refund(p.getId(), null, null, "Job đối soát");
                if (outcome.success()) {
                    run.setRefunded(run.getRefunded() + 1);
                    items.add(item(p, "REFUNDED", "Hoàn tiền lại thành công"));
                } else {
                    run.setErrors(run.getErrors() + 1);
                    items.add(item(p, "REFUND_FAILED", outcome.message()));
                }
            } catch (RuntimeException e) {
                run.setErrors(run.getErrors() + 1);
                items.add(item(p, "ERROR", e.getMessage()));
            }
        }
    }

    public PageResponse<ReconcileRunResponse> runs(int page, int size) {
        var pageable = PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 100), Sort.by(Sort.Direction.DESC, "id"));
        return tx.execute(s -> PageResponse.of(runRepository.findAll(pageable), r -> ReconcileRunResponse.from(r, false)));
    }

    public ReconcileRunResponse runDetail(Long id) {
        return tx.execute(s -> ReconcileRunResponse.from(runRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy lượt đối soát #" + id)), true));
    }

    private Payment reload(Payment p) {
        return paymentRepository.findById(p.getId()).orElseThrow();
    }

    private ReconcileItem item(Payment p, String action, String detail) {
        return ReconcileItem.builder()
                .paymentId(p.getId())
                .txnRef(p.getTxnRef())
                .bookingId(p.getBookingId())
                .amount(p.getAmount())
                .action(action)
                .detail(detail == null || detail.length() <= 500 ? detail : detail.substring(0, 500))
                .createdAt(LocalDateTime.now(clock))
                .build();
    }

    private static long minutesSince(LocalDateTime time, LocalDateTime now) {
        return time == null ? 0 : Duration.between(time, now).toMinutes();
    }
}
