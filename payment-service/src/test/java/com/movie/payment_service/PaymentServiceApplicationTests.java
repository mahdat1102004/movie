package com.movie.payment_service;

import com.movie.payment_service.client.BookingClient;
import com.movie.payment_service.client.BookingInfo;
import com.movie.payment_service.dto.IncidentResponse;
import com.movie.payment_service.dto.PaymentResponse;
import com.movie.payment_service.dto.ReconcileRunResponse;
import com.movie.payment_service.dto.VnpayResult;
import com.movie.payment_service.entity.*;
import com.movie.payment_service.exception.BadRequestException;
import com.movie.payment_service.messaging.BookingEvent;
import com.movie.payment_service.messaging.BookingEventListener;
import com.movie.payment_service.repository.IncidentRepository;
import com.movie.payment_service.repository.MockVnpayTransactionRepository;
import com.movie.payment_service.repository.PaymentRepository;
import com.movie.payment_service.repository.ReconcileRunRepository;
import com.movie.payment_service.service.*;
import com.movie.payment_service.vnpay.VnpaySigner;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.movie.payment_service.TestConfig.NOW;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestConfig.class)
class PaymentServiceApplicationTests {
    static final String SECRET = "cineticket-mock-secret";
    static final String ALICE = "user-alice";
    static final String BOOKING = "11111111-2222-3333-4444-555555555555";

    @Autowired PaymentService paymentService;
    @Autowired MockGatewayService mockGateway;
    @Autowired ReconcileService reconcileService;
    @Autowired IncidentActionService incidentActions;
    @Autowired IncidentService incidentService;
    @Autowired BookingEventListener bookingEventListener;
    @Autowired PaymentRepository paymentRepository;
    @Autowired IncidentRepository incidentRepository;
    @Autowired ReconcileRunRepository runRepository;
    @Autowired MockVnpayTransactionRepository mockRepository;
    @Autowired TestConfig.MutableClock clock;
    @Autowired TestConfig.RecordingPublisher events;
    @Autowired MockMvc mockMvc;
    @MockitoBean BookingClient bookingClient;

    @BeforeEach
    void setUp() {
        runRepository.deleteAll();
        incidentRepository.deleteAll();
        paymentRepository.deleteAll();
        mockRepository.deleteAll();
        clock.reset();
        events.events.clear();
        events.resent.clear();
        when(bookingClient.startPayment(eq(BOOKING), eq(ALICE), anyString())).thenAnswer(inv ->
                new BookingInfo(BOOKING, ALICE, "alice", "PAYING", 180000L, NOW.plusMinutes(15), NOW.plusHours(3),
                        "Phim A", "Rạp 1", inv.getArgument(2), null, null, null));
    }

    Map<String, String> query(String url) {
        Map<String, String> params = new LinkedHashMap<>();
        for (String pair : url.substring(url.indexOf('?') + 1).split("&")) {
            String[] kv = pair.split("=", 2);
            params.put(kv[0], java.net.URLDecoder.decode(kv[1], StandardCharsets.UTF_8));
        }
        return params;
    }

    Map<String, String> callback(PaymentResponse p, String responseCode, long amount) {
        Map<String, String> r = new LinkedHashMap<>();
        r.put("vnp_Amount", String.valueOf(amount * 100));
        r.put("vnp_BankCode", "NCB");
        r.put("vnp_OrderInfo", "Thanh toan");
        r.put("vnp_PayDate", "20261207100500");
        r.put("vnp_ResponseCode", responseCode);
        r.put("vnp_TmnCode", "CINEMOCK");
        r.put("vnp_TransactionNo", "14123456");
        r.put("vnp_TransactionStatus", "00".equals(responseCode) ? "00" : "02");
        r.put("vnp_TxnRef", p.txnRef());
        r.put("vnp_SecureHash", VnpaySigner.hmacSha512(SECRET, VnpaySigner.canonical(r)));
        return r;
    }

    @Test
    void kyVaKiemChuKy_VNPay() {
        Map<String, String> params = new LinkedHashMap<>();
        params.put("vnp_Amount", "18000000");
        params.put("vnp_OrderInfo", "Thanh toan ve xem phim");
        params.put("vnp_TxnRef", "ABC");
        params.put("vnp_SecureHash", VnpaySigner.hmacSha512("k", VnpaySigner.canonical(params)));
        assertThat(VnpaySigner.canonical(params)).isEqualTo("vnp_Amount=18000000&vnp_OrderInfo=Thanh+toan+ve+xem+phim&vnp_TxnRef=ABC");
        assertThat(VnpaySigner.verify("k", params)).isTrue();
        params.put("vnp_Amount", "100");
        assertThat(VnpaySigner.verify("k", params)).isFalse();
    }

    @Test
    void taoGiaoDich_coLinkKy_vaDungLaiKhiConHan() {
        PaymentResponse p = paymentService.create(ALICE, "alice", BOOKING, "127.0.0.1");

        assertThat(p.status()).isEqualTo(PaymentStatus.PENDING);
        assertThat(p.payUrl()).startsWith("http://localhost:5173/payment/vnpay-mock?");
        Map<String, String> q = query(p.payUrl());
        assertThat(q).containsEntry("vnp_Amount", "18000000").containsEntry("vnp_TxnRef", p.txnRef())
                .containsEntry("vnp_Command", "pay").containsKey("vnp_ExpireDate");
        assertThat(VnpaySigner.verify(SECRET, q)).isTrue();
        assertThat(paymentService.create(ALICE, "alice", BOOKING, null).txnRef()).isEqualTo(p.txnRef());
    }

    @Test
    void ipnThanhCong_chiXuLyMotLan_vaChanChuKySaiSaiTien() {
        PaymentResponse p = paymentService.create(ALICE, "alice", BOOKING, null);

        Map<String, String> bad = callback(p, "00", 180000);
        bad.put("vnp_SecureHash", "deadbeef");
        assertThat(paymentService.handleCallback(bad, "IPN").rspCode()).isEqualTo("97");
        assertThat(paymentService.handleCallback(callback(p, "00", 1000), "IPN").rspCode()).isEqualTo("04");
        assertThat(incidentRepository.findAll()).extracting(Incident::getType).containsExactly(IncidentType.AMOUNT_MISMATCH);

        VnpayResult ok = paymentService.handleCallback(callback(p, "00", 180000), "IPN");
        assertThat(ok.rspCode()).isEqualTo("00");
        assertThat(paymentService.handleCallback(callback(p, "00", 180000), "RETURN").rspCode()).isEqualTo("02");

        Payment saved = paymentRepository.findByTxnRef(p.txnRef()).orElseThrow();
        assertThat(saved.getStatus()).isEqualTo(PaymentStatus.SUCCESS);
        assertThat(saved.getTransactionNo()).isEqualTo("14123456");
        assertThat(events.types()).containsExactly("payment.succeeded");
    }

    @Test
    void khachHuyTrenVNPay_thiBaoThatBai() {
        PaymentResponse p = paymentService.create(ALICE, "alice", BOOKING, null);
        VnpayResult r = paymentService.handleCallback(callback(p, "24", 180000), "RETURN");
        assertThat(r.status()).isEqualTo("FAILED");
        assertThat(r.detail()).contains("hủy");
        assertThat(events.events).singleElement().satisfies(e -> {
            assertThat(e.type()).isEqualTo("payment.failed");
            assertThat(e.bookingId()).isEqualTo(BOOKING);
        });
    }

    @Test
    void congGiaLap_traThanhCong_guiIpnVaTraVeTrangKetQua() {
        PaymentResponse p = paymentService.create(ALICE, "alice", BOOKING, null);
        String q = p.payUrl().substring(p.payUrl().indexOf('?') + 1);

        Map<String, String> res = mockGateway.pay(q, "SUCCESS");

        assertThat(res.get("redirectUrl")).startsWith("http://localhost:5173/payment/vnpay-return?");
        assertThat(paymentRepository.findByTxnRef(p.txnRef()).orElseThrow().getStatus()).isEqualTo(PaymentStatus.SUCCESS);
        assertThat(paymentService.handleCallback(query(res.get("redirectUrl")), "RETURN").rspCode()).isEqualTo("02");
        assertThatThrownBy(() -> mockGateway.pay(q.replace("vnp_Amount=18000000", "vnp_Amount=100"), "SUCCESS"))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void jobDoiSoat_matIpn_vanXacNhanVe_vaHuyDonQuaHan() {
        PaymentResponse paid = paymentService.create(ALICE, "alice", BOOKING, null);
        mockGateway.pay(paid.payUrl().substring(paid.payUrl().indexOf('?') + 1), "SUCCESS_NO_CALLBACK");
        assertThat(paymentRepository.findByTxnRef(paid.txnRef()).orElseThrow().getStatus()).isEqualTo(PaymentStatus.PENDING);

        String other = "99999999-2222-3333-4444-555555555555";
        when(bookingClient.startPayment(eq(other), eq(ALICE), anyString())).thenAnswer(inv ->
                new BookingInfo(other, ALICE, "alice", "PAYING", 90000L, NOW.plusMinutes(15), NOW.plusHours(3),
                        "Phim A", "Rạp 1", inv.getArgument(2), null, null, null));
        PaymentResponse abandoned = paymentService.create(ALICE, "alice", other, null);

        clock.advance(Duration.ofMinutes(3));
        ReconcileRunResponse first = reconcileService.run("test");
        assertThat(first.scanned()).isEqualTo(2);
        assertThat(first.confirmed()).isEqualTo(1);
        assertThat(first.items()).extracting(ReconcileRunResponse.Item::action).containsExactlyInAnyOrder("CONFIRMED", "STILL_PENDING");
        assertThat(paymentRepository.findByTxnRef(paid.txnRef()).orElseThrow().getConfirmSource()).isEqualTo("RECONCILE");

        clock.advance(Duration.ofMinutes(15));
        ReconcileRunResponse second = reconcileService.run("test");
        assertThat(second.cancelled()).isEqualTo(1);
        assertThat(paymentRepository.findByTxnRef(abandoned.txnRef()).orElseThrow().getStatus()).isEqualTo(PaymentStatus.EXPIRED);
        assertThat(events.types()).containsExactly("payment.succeeded", "payment.failed", "payment.succeeded");
        assertThat(second.republished()).isEqualTo(1);
        assertThat(runRepository.count()).isEqualTo(2);
    }

    @Test
    void daTruTienMaKhongGiuDuocGhe_tuHoanTien_vaGhiSuCo() {
        PaymentResponse p = paymentService.create(ALICE, "alice", BOOKING, null);
        mockGateway.pay(p.payUrl().substring(p.payUrl().indexOf('?') + 1), "SUCCESS");
        events.events.clear();

        bookingEventListener.onBookingEvent(new BookingEvent("e1", "booking.refund-requested", BOOKING, ALICE, "alice",
                p.txnRef(), null, null, "Phim A", "Rạp 1", "Phòng 1", null, List.of("A1"), 180000L,
                "SEAT_RELEASED", "Ghế A1 đã có người khác đặt", null));

        Payment saved = paymentRepository.findByTxnRef(p.txnRef()).orElseThrow();
        assertThat(saved.getStatus()).isEqualTo(PaymentStatus.REFUNDED);
        assertThat(events.types()).containsExactly("payment.refunded");
        Incident incident = incidentRepository.findAll().get(0);
        assertThat(incident.getType()).isEqualTo(IncidentType.CHARGED_NO_SEAT);
        assertThat(incident.getStatus()).isEqualTo(IncidentStatus.RESOLVED);
        assertThat(incidentActions.openCount()).isZero();
    }

    @Test
    void donKet_guiLaiMotLan_roiMoSuCo_vaTuDongKhiVeDuocXacNhan() {
        PaymentResponse p = paymentService.create(ALICE, "alice", BOOKING, null);
        mockGateway.pay(p.payUrl().substring(p.payUrl().indexOf('?') + 1), "SUCCESS");
        events.events.clear();
        clock.advance(Duration.ofMinutes(11));

        assertThat(reconcileService.run("test").republished()).isEqualTo(1);
        assertThat(events.types()).containsExactly("payment.succeeded");
        assertThat(reconcileService.run("test").incidents()).isEqualTo(1);
        assertThat(incidentActions.openCount()).isEqualTo(1);

        bookingEventListener.onBookingEvent(new BookingEvent("e2", "booking.confirmed", BOOKING, ALICE, "alice",
                p.txnRef(), null, null, null, null, null, null, List.of(), 180000L, null, null, null));
        assertThat(incidentActions.openCount()).isZero();
    }

    @Test
    void suCoTuHangDoiLoi_adminGuiLai_vaDongCanGhiChu() {
        MessageProperties props = new MessageProperties();
        props.setConsumerQueue("notification.dlq");
        props.setHeader("x-source-queue", "notification.ticket-email");
        props.setHeader("x-source-service", "notification-service");
        props.setHeader("x-exception-message", "Mail server không phản hồi");
        String body = "{\"type\":\"booking.confirmed\",\"bookingId\":\"" + BOOKING + "\",\"txnRef\":\"T1\"}";
        Incident incident = incidentService.fromDeadLetter(new Message(body.getBytes(StandardCharsets.UTF_8), props));

        IncidentResponse detail = incidentActions.detail(incident.getId());
        assertThat(detail.title()).isEqualTo("Gửi email vé thất bại");
        assertThat(detail.availableActions()).contains("RETRY", "CLOSE");
        assertThatThrownBy(() -> incidentActions.act(incident.getId(), "CLOSE", " ", "admin"))
                .isInstanceOf(BadRequestException.class);

        IncidentResponse after = incidentActions.act(incident.getId(), "RETRY", null, "admin");
        assertThat(after.status()).isEqualTo("RESOLVED");
        assertThat(after.resolvedBy()).isEqualTo("admin");
        assertThat(after.actions()).extracting(IncidentResponse.Action::action).containsExactly("CREATED", "RETRY", "RESOLVED");
        assertThat(events.resent).singleElement().asString().startsWith("notification.ticket-email|");
    }

    @Test
    void apiQuanTri_canQuaGatewayVaQuyenAdmin_ipnThiCongKhai() throws Exception {
        mockMvc.perform(get("/api/v1/payments/admin/incidents")).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/payments/admin/incidents").header("X-Gateway-Secret", "test-gateway-secret")
                .header("X-User-Id", "u").header("X-User-Role", "USER")).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/payments/admin/incidents/open-count").header("X-Gateway-Secret", "test-gateway-secret")
                .header("X-User-Id", "u").header("X-User-Role", "ADMIN")).andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(0));
        mockMvc.perform(get("/api/v1/payments/vnpay/ipn").param("vnp_TxnRef", "x").param("vnp_SecureHash", "y"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.RspCode").value("97"));
    }
}
