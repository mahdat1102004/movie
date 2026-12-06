package com.movie.booking_service.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "app.booking")
public record BookingProperties(
        @DefaultValue("10") int holdMinutes,
        @DefaultValue("15") int cutoffMinutes,
        @DefaultValue("8") int maxSeats,
        @DefaultValue("20000") long vipSurcharge
) {
}
