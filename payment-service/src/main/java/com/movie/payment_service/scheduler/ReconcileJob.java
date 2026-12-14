package com.movie.payment_service.scheduler;

import com.movie.payment_service.config.ReconcileProperties;
import com.movie.payment_service.service.ReconcileService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class ReconcileJob {

    private final ReconcileService reconcileService;
    private final ReconcileProperties props;

    @Scheduled(cron = "${app.reconcile.cron:0 */5 * * * *}", zone = "Asia/Ho_Chi_Minh")
    public void run() {
        if (!props.enabled()) return;
        try {
            reconcileService.run("Lịch 5 phút");
        } catch (RuntimeException e) {
            log.error("PAYMENT_ERROR kind=reconcile-run error={}", e.getMessage());
        }
    }
}
