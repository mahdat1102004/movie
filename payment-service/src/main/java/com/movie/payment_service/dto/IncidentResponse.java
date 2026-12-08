package com.movie.payment_service.dto;

import com.movie.payment_service.entity.Incident;
import com.movie.payment_service.entity.IncidentAction;

import java.time.LocalDateTime;
import java.util.List;

public record IncidentResponse(
        Long id, String type, String typeLabel, String status, String title,
        String bookingId, String txnRef, String userId, String userName, Long amount,
        String errorMessage, String sourceService, String sourceQueue, String routingKey, String payload,
        int occurrences, LocalDateTime createdAt, LocalDateTime updatedAt,
        LocalDateTime resolvedAt, String resolvedBy, String resolutionNote,
        List<String> availableActions, PaymentResponse payment, List<Action> actions
) {
    public record Action(Long id, String action, String actor, String note, boolean success, String message,
                         LocalDateTime createdAt) {
        static Action from(IncidentAction a) {
            return new Action(a.getId(), a.getAction(), a.getActor(), a.getNote(), a.isSuccess(), a.getMessage(), a.getCreatedAt());
        }
    }

    public static IncidentResponse summary(Incident i) {
        return of(i, null, null, false);
    }

    public static IncidentResponse of(Incident i, List<String> availableActions, PaymentResponse payment, boolean withActions) {
        return new IncidentResponse(i.getId(), i.getType().name(), i.getType().label(), i.getStatus().name(), i.getTitle(),
                i.getBookingId(), i.getTxnRef(), i.getUserId(), i.getUserName(), i.getAmount(),
                i.getErrorMessage(), i.getSourceService(), i.getSourceQueue(), i.getRoutingKey(),
                withActions ? i.getPayload() : null,
                i.getOccurrences(), i.getCreatedAt(), i.getUpdatedAt(),
                i.getResolvedAt(), i.getResolvedBy(), i.getResolutionNote(),
                availableActions, payment,
                withActions ? i.getActions().stream().map(Action::from).toList() : null);
    }
}
