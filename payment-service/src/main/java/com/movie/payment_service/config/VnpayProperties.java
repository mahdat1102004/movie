package com.movie.payment_service.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "app.vnpay")
public record VnpayProperties(
        @DefaultValue("auto") String mode,
        @DefaultValue("") String tmnCode,
        @DefaultValue("") String hashSecret,
        @DefaultValue("https://sandbox.vnpayment.vn/paymentv2/vpcpay.html") String payUrl,
        @DefaultValue("https://sandbox.vnpayment.vn/merchant_webapi/api/transaction") String apiUrl,
        @DefaultValue("http://localhost:5173/payment/vnpay-return") String returnUrl,
        @DefaultValue("http://localhost:5173/payment/vnpay-mock") String mockPageUrl,
        @DefaultValue("cineticket-mock-secret") String mockSecret,
        @DefaultValue("false") boolean mockRefundFail,
        @DefaultValue("2.1.0") String version,
        @DefaultValue("15") int expireMinutes,
        @DefaultValue("127.0.0.1") String serverIp
) {
    public boolean mock() {
        if ("mock".equalsIgnoreCase(mode)) return true;
        if ("sandbox".equalsIgnoreCase(mode)) return false;
        return tmnCode == null || tmnCode.isBlank() || hashSecret == null || hashSecret.isBlank();
    }

    public String secret() {
        return mock() ? mockSecret : hashSecret;
    }

    public String terminal() {
        return mock() ? "CINEMOCK" : tmnCode;
    }

    public String modeName() {
        return mock() ? "MOCK" : "SANDBOX";
    }
}
