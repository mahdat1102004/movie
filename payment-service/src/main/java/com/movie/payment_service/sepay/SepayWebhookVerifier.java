package com.movie.payment_service.sepay;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

public final class SepayWebhookVerifier {

    public static final long TOLERANCE_SECONDS = 300;

    private SepayWebhookVerifier() {
    }

    public static String sign(String secret, String timestamp, byte[] rawBody) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            mac.update((timestamp + ".").getBytes(StandardCharsets.UTF_8));
            mac.update(rawBody);
            return "sha256=" + HexFormat.of().formatHex(mac.doFinal());
        } catch (Exception e) {
            throw new IllegalStateException("Không tính được chữ ký webhook", e);
        }
    }

    public static boolean verify(String secret, String signature, String timestamp, byte[] rawBody, long nowEpochSeconds) {
        if (secret == null || secret.isBlank() || signature == null || timestamp == null) return false;
        long ts;
        try {
            ts = Long.parseLong(timestamp.trim());
        } catch (NumberFormatException e) {
            return false;
        }
        if (Math.abs(nowEpochSeconds - ts) > TOLERANCE_SECONDS) return false;
        String expected = sign(secret, timestamp.trim(), rawBody);
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                signature.trim().toLowerCase().getBytes(StandardCharsets.UTF_8));
    }
}
