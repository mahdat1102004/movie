package com.movie.payment_service.vnpay;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Map;
import java.util.StringJoiner;
import java.util.TreeMap;

public final class VnpaySigner {

    public static final String SECURE_HASH = "vnp_SecureHash";
    public static final String SECURE_HASH_TYPE = "vnp_SecureHashType";

    private VnpaySigner() {
    }

    public static String hmacSha512(String key, String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA512");
            mac.init(new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), "HmacSHA512"));
            return HexFormat.of().formatHex(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("Không tạo được chữ ký HMAC SHA512", e);
        }
    }

    public static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.US_ASCII);
    }

    public static String canonical(Map<String, String> params) {
        StringJoiner joiner = new StringJoiner("&");
        new TreeMap<>(params).forEach((key, value) -> {
            if (key.startsWith("vnp_") && !SECURE_HASH.equals(key) && !SECURE_HASH_TYPE.equals(key)
                    && value != null && !value.isEmpty()) {
                joiner.add(encode(key) + "=" + encode(value));
            }
        });
        return joiner.toString();
    }

    public static String signedQuery(String secret, Map<String, String> params) {
        String query = canonical(params);
        return query + "&" + SECURE_HASH + "=" + hmacSha512(secret, query);
    }

    public static boolean verify(String secret, Map<String, String> params) {
        String provided = params.get(SECURE_HASH);
        if (provided == null || provided.isBlank()) return false;
        String expected = hmacSha512(secret, canonical(params));
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.US_ASCII),
                provided.toLowerCase().getBytes(StandardCharsets.US_ASCII));
    }

    public static String pipeHash(String secret, String... values) {
        StringJoiner joiner = new StringJoiner("|");
        for (String v : values) joiner.add(v == null ? "" : v);
        return hmacSha512(secret, joiner.toString());
    }
}
