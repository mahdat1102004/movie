package com.movie.payment_service.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "app.sepay")
public record SepayProperties(
        @DefaultValue("") String merchantId,
        @DefaultValue("") String secretKey,
        @DefaultValue("") String ipnSecret,
        @DefaultValue("https://pay-sandbox.sepay.vn/v1/checkout/init") String checkoutUrl,
        @DefaultValue("https://pgapi-sandbox.sepay.vn/v1") String apiUrl,
        @DefaultValue("http://localhost:5173/payment/sepay-return") String returnUrl,
        @DefaultValue("") String paymentMethod,
        @DefaultValue("") String bankAccount,
        @DefaultValue("") String bankName,
        @DefaultValue("") String accountHolder,
        @DefaultValue("") String apiToken,
        @DefaultValue("") String webhookSecret,
        @DefaultValue("https://userapi-sandbox.sepay.vn") String userApiUrl,
        @DefaultValue("https://qr.sepay.vn/img") String qrUrl,
        @DefaultValue("CT") String codePrefix
) {
    public boolean transferConfigured() {
        return notBlank(bankAccount) && notBlank(bankName);
    }

    public boolean configured() {
        return !transferConfigured() && notBlank(merchantId) && notBlank(secretKey);
    }

    public String modeName() {
        return secretKey != null && secretKey.startsWith("spsk_live_") ? "SEPAY_LIVE" : "SEPAY";
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }
}
