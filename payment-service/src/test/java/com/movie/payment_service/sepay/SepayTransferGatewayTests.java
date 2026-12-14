package com.movie.payment_service.sepay;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.movie.payment_service.config.SepayProperties;
import com.movie.payment_service.entity.Payment;
import com.movie.payment_service.vnpay.VnpayGateway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class SepayTransferGatewayTests {
    private final ObjectMapper mapper = new ObjectMapper();
    private MockRestServiceServer server;
    private SepayTransferGateway gateway;
    private Payment payment;

    private static SepayProperties props(String token) {
        return new SepayProperties("", "", "", "https://pay-sandbox.sepay.vn/v1/checkout/init", "https://pgapi-sandbox.sepay.vn/v1",
                "http://localhost:5173/payment/sepay-return", "", "0000000001", "Vietcombank", "CINETICKET",
                token, "", "https://userapi-sandbox.sepay.vn", "https://qr.sepay.vn/img", "CT");
    }

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        gateway = new SepayTransferGateway(props("tok-123"), builder.build(), mapper);
        payment = Payment.builder().txnRef("CTAB12CD34").userId("u1").amount(150000L).build();
        payment.setCreatedAt(LocalDateTime.of(2026, 12, 13, 20, 0));
    }

    private void reply(String json) {
        server.expect(method(HttpMethod.GET))
                .andExpect(queryParam("q", "CTAB12CD34"))
                .andExpect(header("Authorization", "Bearer tok-123"))
                .andRespond(withSuccess(json, MediaType.APPLICATION_JSON));
    }

    @Test
    void timThayKhoanChuyenDungMaDungTien_thiThanhCong() {
        reply("""
                {"data":[
                  {"id":"1","transfer_type":"in","code":"CTZZZZZZZZ","amount_in":150000,"transaction_content":"khac"},
                  {"id":"2","transfer_type":"in","code":null,"amount_in":150000,"reference_number":"FT123","bank_brand_name":"Vietcombank",
                   "transaction_content":"NGUYEN VAN A chuyen tien ctab12cd34 ve phim"}
                ]}""");
        VnpayGateway.QueryResult r = gateway.query(payment);
        assertThat(r.reachable()).isTrue();
        assertThat(r.responseCode()).isEqualTo("00");
        assertThat(r.transactionStatus()).isEqualTo("00");
        assertThat(r.transactionNo()).isEqualTo("FT123");
        assertThat(r.amount()).isEqualTo(150000L);
        server.verify();
    }

    @Test
    void chuyenThieuTien_khongXacNhan() {
        reply("""
                {"data":[{"id":"9","transfer_type":"in","code":"CTAB12CD34","amount_in":100000}]}""");
        VnpayGateway.QueryResult r = gateway.query(payment);
        assertThat(r.transactionStatus()).isEqualTo("01");
        assertThat(r.message()).contains("100000").contains("150000");
    }

    @Test
    void chuaCoKhoanChuyen_hoacChiCoTienRa_thiChoTiep() {
        reply("""
                {"data":[{"id":"3","transfer_type":"out","code":"CTAB12CD34","amount_in":0}]}""");
        VnpayGateway.QueryResult r = gateway.query(payment);
        assertThat(r.reachable()).isTrue();
        assertThat(r.responseCode()).isEqualTo("91");
        assertThat(r.transactionStatus()).isNull();
    }

    @Test
    void sepayLoi_thiBaoKhongGoiDuoc_deJobThuLai() {
        server.expect(method(HttpMethod.GET)).andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR).body("boom"));
        VnpayGateway.QueryResult r = gateway.query(payment);
        assertThat(r.reachable()).isFalse();
        assertThat(r.message()).contains("500");
    }

    @Test
    void chuaCauHinhToken_thiKhongGoiSepay() {
        SepayTransferGateway noToken = new SepayTransferGateway(props(""), RestClient.create(), mapper);
        assertThat(noToken.query(payment).reachable()).isFalse();
    }

    @Test
    void hoanTien_chuyenKhoan_phaiLamTay() {
        assertThat(gateway.refund(payment, "admin", "khach huy").success()).isFalse();
    }
}
