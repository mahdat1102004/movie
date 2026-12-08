package com.movie.payment_service.vnpay;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public final class VnpayDates {
    public static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private VnpayDates() {
    }

    public static String format(LocalDateTime time) {
        return time.format(FORMAT);
    }

    public static LocalDateTime parse(String value) {
        if (value == null || value.length() != 14) return null;
        try {
            return LocalDateTime.parse(value, FORMAT);
        } catch (RuntimeException e) {
            return null;
        }
    }
}
