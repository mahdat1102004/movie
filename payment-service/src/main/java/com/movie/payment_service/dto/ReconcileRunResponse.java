package com.movie.payment_service.dto;

import com.movie.payment_service.entity.ReconcileItem;
import com.movie.payment_service.entity.ReconcileRun;

import java.time.LocalDateTime;
import java.util.List;

public record ReconcileRunResponse(
        Long id, String triggerBy, LocalDateTime startedAt, LocalDateTime finishedAt, long durationMs,
        int scanned, int confirmed, int cancelled, int republished, int refunded, int incidents, int errors,
        List<Item> items
) {
    public record Item(Long id, String paymentId, String txnRef, String bookingId, Long amount, String action,
                       String detail, LocalDateTime createdAt) {
        static Item from(ReconcileItem i) {
            return new Item(i.getId(), i.getPaymentId(), i.getTxnRef(), i.getBookingId(), i.getAmount(), i.getAction(),
                    i.getDetail(), i.getCreatedAt());
        }
    }

    public static ReconcileRunResponse from(ReconcileRun r, boolean withItems) {
        return new ReconcileRunResponse(r.getId(), r.getTriggerBy(), r.getStartedAt(), r.getFinishedAt(), r.getDurationMs(),
                r.getScanned(), r.getConfirmed(), r.getCancelled(), r.getRepublished(), r.getRefunded(), r.getIncidents(),
                r.getErrors(), withItems ? r.getItems().stream().map(Item::from).toList() : null);
    }
}
