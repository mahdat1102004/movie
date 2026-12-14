package com.movie.payment_service.sepay;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class SepaySigner {

    private static final Set<String> SIGNED = Set.of(
            "merchant", "env", "operation", "payment_method", "order_amount", "currency",
            "order_invoice_number", "order_description", "customer_id",
            "agreement_id", "agreement_name", "agreement_type",
            "agreement_payment_frequency", "agreement_amount_per_payment",
            "success_url", "error_url", "cancel_url");

    private SepaySigner() {
    }

    public static String sign(String secretKey, Map<String, String> orderedFields) {
        List<String> parts = new ArrayList<>();
        orderedFields.forEach((k, v) -> {
            if (SIGNED.contains(k) && v != null) parts.add(k + "=" + v);
        });
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secretKey.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] raw = mac.doFinal(String.join(",", parts).getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(raw);
        } catch (Exception e) {
            throw new IllegalStateException("Không tạo được chữ ký SePay", e);
        }
    }
}
