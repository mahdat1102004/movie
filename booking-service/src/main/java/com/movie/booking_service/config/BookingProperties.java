package com.movie.booking_service.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "app.booking")
public record BookingProperties(
        @DefaultValue("10") int holdMinutes,
        @DefaultValue("15") int paymentMinutes,
        @DefaultValue("30") int cancelCutoffMinutes,
        @DefaultValue("15") int cutoffMinutes,
        @DefaultValue("8") int maxSeats,
        @DefaultValue("20000") long vipSurcharge,
        @DefaultValue("20000") long coupleSurcharge,
        @DefaultValue("10000") long studentDiscount,
        @DefaultValue("15000") long seniorDiscount
) {
}
