package com.movie.payment_service.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "app.reconcile")
public record ReconcileProperties(
        @DefaultValue("true") boolean enabled,
        @DefaultValue("2") int minAgeMinutes,
        @DefaultValue("2") int expireGraceMinutes,
        @DefaultValue("10") int stuckMinutes,
        @DefaultValue("3") int maxRefundAttempts
) {
}
