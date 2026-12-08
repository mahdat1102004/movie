package com.movie.payment_service.controller;

import com.movie.payment_service.dto.*;
import com.movie.payment_service.entity.PaymentStatus;
import com.movie.payment_service.repository.PaymentRepository;
import com.movie.payment_service.service.IncidentActionService;
import com.movie.payment_service.service.ReconcileService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/payments/admin")
@RequiredArgsConstructor
public class AdminPaymentController {

    private final IncidentActionService incidentActionService;
    private final ReconcileService reconcileService;
    private final PaymentRepository paymentRepository;

    @GetMapping("/incidents")
    public PageResponse<IncidentResponse> incidents(@RequestParam(defaultValue = "OPEN") String status,
                                                    @RequestParam(required = false) String type,
                                                    @RequestParam(required = false) String keyword,
                                                    @RequestParam(defaultValue = "0") int page,
                                                    @RequestParam(defaultValue = "20") int size) {
        return incidentActionService.search(status, type, keyword, page, size);
    }

    @GetMapping("/incidents/open-count")
    public Map<String, Long> openCount() {
        return Map.of("count", incidentActionService.openCount());
    }

    @GetMapping("/incidents/{id}")
    public IncidentResponse incident(@PathVariable Long id) {
        return incidentActionService.detail(id);
    }

    @PostMapping("/incidents/{id}/actions")
    public IncidentResponse act(@PathVariable Long id, @Valid @RequestBody IncidentActionRequest request,
                                @RequestHeader(value = "X-User-Name", required = false) String actor) {
        return incidentActionService.act(id, request.action(), request.note(), actor);
    }

    @GetMapping("/reconcile-runs")
    public PageResponse<ReconcileRunResponse> runs(@RequestParam(defaultValue = "0") int page,
                                                   @RequestParam(defaultValue = "20") int size) {
        return reconcileService.runs(page, size);
    }

    @GetMapping("/reconcile-runs/{id}")
    public ReconcileRunResponse run(@PathVariable Long id) {
        return reconcileService.runDetail(id);
    }

    @PostMapping("/reconcile-runs")
    public ReconcileRunResponse runNow(@RequestHeader(value = "X-User-Name", required = false) String actor) {
        return reconcileService.run("Admin " + (actor == null || actor.isBlank() ? "" : actor) + " bấm chạy ngay");
    }

    @GetMapping("/payments")
    @Transactional(readOnly = true)
    public PageResponse<PaymentResponse> payments(@RequestParam(required = false) PaymentStatus status,
                                                  @RequestParam(required = false) String keyword,
                                                  @RequestParam(defaultValue = "0") int page,
                                                  @RequestParam(defaultValue = "20") int size) {
        var pageable = PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 100), Sort.by(Sort.Direction.DESC, "createdAt"));
        return PageResponse.of(paymentRepository.search(status, keyword == null || keyword.isBlank() ? null : keyword.trim(), pageable),
                PaymentResponse::from);
    }
}
