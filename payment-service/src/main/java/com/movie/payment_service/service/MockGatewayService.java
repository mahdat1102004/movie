package com.movie.payment_service.service;

import com.movie.payment_service.config.SepayProperties;
import com.movie.payment_service.config.VnpayProperties;
import com.movie.payment_service.dto.VnpayResult;
import com.movie.payment_service.entity.MockVnpayTransaction;
import com.movie.payment_service.entity.Payment;
import com.movie.payment_service.exception.BadRequestException;
import com.movie.payment_service.exception.NotFoundException;
import com.movie.payment_service.repository.MockVnpayTransactionRepository;
import com.movie.payment_service.repository.PaymentRepository;
import com.movie.payment_service.vnpay.VnpayDates;
import com.movie.payment_service.vnpay.VnpaySigner;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class MockGatewayService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final VnpayProperties vnpay;
    private final SepayProperties sepay;
    private final PaymentRepository paymentRepository;
    private final MockVnpayTransactionRepository mockRepository;
    private final PaymentService paymentService;
    private final Clock clock;

    public Map<String, Object> describe(String query) {
        ensureMock();
        Map<String, String> params = parse(query);
        Payment payment = verified(params);
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("txnRef", payment.getTxnRef());
        info.put("amount", payment.getAmount());
        info.put("orderInfo", payment.getOrderInfo());
        info.put("expiresAt", payment.getExpiresAt());
        info.put("status", payment.getStatus());
        return info;
    }

    @Transactional
    public Map<String, String> pay(String query, String outcome) {
        ensureMock();
        Map<String, String> params = parse(query);
        Payment payment = verified(params);
        LocalDateTime now = LocalDateTime.now(clock);
        if (payment.getExpiresAt() != null && now.isAfter(payment.getExpiresAt())) {
            throw new BadRequestException("Giao dịch đã hết hạn thanh toán (mã 11)");
        }
        boolean paid = outcome.startsWith("SUCCESS");
        String responseCode = paid ? "00" : "CANCELLED".equals(outcome) ? "24" : "51";
        String transactionNo = String.valueOf(14_000_000 + RANDOM.nextInt(1_000_000));
        String payDate = VnpayDates.format(now);
        mockRepository.save(MockVnpayTransaction.builder()
                .txnRef(payment.getTxnRef())
                .amount(payment.getAmount())
                .responseCode(responseCode)
                .transactionStatus(paid ? "00" : "02")
                .transactionNo(paid ? transactionNo : "0")
                .bankCode("NCB")
                .payDate(payDate)
                .refunded(false)
                .createdAt(now)
                .build());
        log.info("MOCK_VNPAY txnRef={} bookingId={} outcome={}", payment.getTxnRef(), payment.getBookingId(), outcome);

        Map<String, String> result = new LinkedHashMap<>();
        result.put("vnp_Amount", String.valueOf(payment.getAmount() * 100));
        result.put("vnp_BankCode", "NCB");
        result.put("vnp_CardType", "ATM");
        result.put("vnp_OrderInfo", payment.getOrderInfo());
        result.put("vnp_PayDate", payDate);
        result.put("vnp_ResponseCode", responseCode);
        result.put("vnp_TmnCode", vnpay.terminal());
        result.put("vnp_TransactionNo", paid ? transactionNo : "0");
        result.put("vnp_TransactionStatus", paid ? "00" : "02");
        result.put("vnp_TxnRef", payment.getTxnRef());
        String signed = VnpaySigner.signedQuery(vnpay.secret(), result);

        Map<String, String> response = new LinkedHashMap<>();
        if ("SUCCESS_NO_CALLBACK".equals(outcome)) {
            response.put("redirectUrl", "/checkout/" + payment.getBookingId() + "?lost=1");
            return response;
        }
        if ("SUCCESS".equals(outcome)) {
            Map<String, String> ipn = parse(signed);
            VnpayResult r = paymentService.handleCallback(ipn, "IPN");
            log.info("MOCK_VNPAY gửi IPN txnRef={} rsp={}", payment.getTxnRef(), r.rspCode());
        }
        response.put("redirectUrl", vnpay.returnUrl() + "?" + signed);
        return response;
    }

    private Payment verified(Map<String, String> params) {
        if (!VnpaySigner.verify(vnpay.secret(), params)) throw new BadRequestException("Chữ ký đường dẫn thanh toán không hợp lệ");
        return paymentRepository.findByTxnRef(params.get("vnp_TxnRef"))
                .orElseThrow(() -> new NotFoundException("Không tìm thấy giao dịch"));
    }

    private void ensureMock() {
        if (!vnpay.mock() || sepay.configured() || sepay.transferConfigured()) throw new NotFoundException("Cổng giả lập chỉ bật khi chưa cấu hình cổng thanh toán thật");
    }

    static Map<String, String> parse(String query) {
        Map<String, String> params = new LinkedHashMap<>();
        String q = query.startsWith("?") ? query.substring(1) : query;
        for (String pair : q.split("&")) {
            if (pair.isEmpty()) continue;
            int i = pair.indexOf('=');
            String key = URLDecoder.decode(i < 0 ? pair : pair.substring(0, i), StandardCharsets.UTF_8);
            String value = i < 0 ? "" : URLDecoder.decode(pair.substring(i + 1), StandardCharsets.UTF_8);
            params.put(key, value);
        }
        return params;
    }
}
