package com.movie.payment_service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.movie.payment_service.config.SepayProperties;
import com.movie.payment_service.entity.Payment;
import com.movie.payment_service.sepay.SepayApiGateway;
import com.movie.payment_service.sepay.SepayCheckout;
import com.movie.payment_service.sepay.SepaySigner;
import com.movie.payment_service.sepay.SepayWebhookVerifier;
import org.junit.jupiter.api.Test;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class SepayTests {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void chuKy_noiCacTruongTheoThuTu_boQuaTruongKhongKy() throws Exception {
        Map<String, String> f = new LinkedHashMap<>();
        f.put("merchant", "SP-TEST-1");
        f.put("currency", "VND");
        f.put("order_amount", "75000");
        f.put("operation", "PURCHASE");
        f.put("order_description", "Thanh toan ve");
        f.put("branch_code", "HCM");
        f.put("order_invoice_number", "INV1");
        String expected = hmac("spsk_test_x",
                "merchant=SP-TEST-1,currency=VND,order_amount=75000,operation=PURCHASE,order_description=Thanh toan ve,order_invoice_number=INV1");
        assertThat(SepaySigner.sign("spsk_test_x", f)).isEqualTo(expected);
    }

    @Test
    void formThanhToan_coDuTruong_vaKyDung() throws Exception {
        SepayProperties props = new SepayProperties("SP-TEST-1", "spsk_test_x", "", "https://pay-sandbox.sepay.vn/v1/checkout/init",
                "https://pgapi-sandbox.sepay.vn/v1", "http://localhost:5173/payment/sepay-return", "",
                "", "", "", "", "", "https://userapi-sandbox.sepay.vn", "https://qr.sepay.vn/img", "CT");
        Payment p = Payment.builder().txnRef("261207170102990889").userId("u1").amount(75000L)
                .orderInfo("Thanh toan ve xem phim don 31216B4D").build();
        Map<String, String> f = new SepayCheckout(props).formFields(p);
        assertThat(List.copyOf(f.keySet())).containsExactly("merchant", "currency", "order_amount", "operation",
                "order_description", "order_invoice_number", "customer_id", "success_url", "error_url", "cancel_url", "signature");
        assertThat(f.get("cancel_url")).isEqualTo("http://localhost:5173/payment/sepay-return?txnRef=261207170102990889&result=cancel");
        String signed = "merchant=SP-TEST-1,currency=VND,order_amount=75000,operation=PURCHASE,order_description=Thanh toan ve xem phim don 31216B4D,"
                + "order_invoice_number=261207170102990889,customer_id=u1,success_url=" + f.get("success_url")
                + ",error_url=" + f.get("error_url") + ",cancel_url=" + f.get("cancel_url");
        assertThat(f.get("signature")).isEqualTo(hmac("spsk_test_x", signed));
    }

    @Test
    void docTrangThaiDon_nhieuDangPhanHoi() throws Exception {
        var ipn = SepayApiGateway.parse(mapper.readTree("""
                {"notification_type":"ORDER_PAID","order":{"order_status":"CAPTURED","order_amount":"75000.00","order_invoice_number":"A"},
                 "transaction":{"transaction_id":"T1","transaction_status":"APPROVED","payment_method":"BANK_TRANSFER"}}"""));
        assertThat(ipn.paid()).isTrue();
        assertThat(ipn.amount()).isEqualTo(75000L);
        assertThat(ipn.transactionId()).isEqualTo("T1");

        var wrapped = SepayApiGateway.parse(mapper.readTree("""
                {"data":{"order_status":"PENDING","order_amount":75000,"order_invoice_number":"A","transactions":[]}}"""));
        assertThat(wrapped.found()).isTrue();
        assertThat(wrapped.paid()).isFalse();
        assertThat(wrapped.failed()).isFalse();

        var cancelled = SepayApiGateway.parse(mapper.readTree("""
                {"data":{"order_status":"CANCELLED","order_invoice_number":"A"}}"""));
        assertThat(cancelled.failed()).isTrue();

        var paidByTxn = SepayApiGateway.parse(mapper.readTree("""
                {"data":{"order_status":"PROCESSING","order_invoice_number":"A",
                 "transactions":[{"id":"9","transaction_status":"APPROVED"}]}}"""));
        assertThat(paidByTxn.paid()).isTrue();
        assertThat(paidByTxn.transactionId()).isEqualTo("9");

        assertThat(SepayApiGateway.parse(mapper.readTree("{\"message\":\"not found\"}")).found()).isFalse();
    }

    @Test
    void webhook_kiemChuKyHmac_vaChanQuaHan() {
        byte[] body = "{\"code\":\"CTABCD2345\",\"transferAmount\":75000}".getBytes(StandardCharsets.UTF_8);
        long now = 1_800_000_000L;
        String sig = SepayWebhookVerifier.sign("whsec", String.valueOf(now), body);
        assertThat(sig).startsWith("sha256=").hasSize(71);
        assertThat(SepayWebhookVerifier.verify("whsec", sig, String.valueOf(now), body, now + 10)).isTrue();
        assertThat(SepayWebhookVerifier.verify("whsec", sig, String.valueOf(now), body, now + 400)).isFalse();
        assertThat(SepayWebhookVerifier.verify("khac", sig, String.valueOf(now), body, now)).isFalse();
        byte[] tampered = "{\"code\":\"CTABCD2345\",\"transferAmount\":1000}".getBytes(StandardCharsets.UTF_8);
        assertThat(SepayWebhookVerifier.verify("whsec", sig, String.valueOf(now), tampered, now)).isFalse();
        assertThat(SepayWebhookVerifier.verify("", sig, String.valueOf(now), body, now)).isFalse();
    }

    private static String hmac(String key, String data) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return Base64.getEncoder().encodeToString(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
    }
}
