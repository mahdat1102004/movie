package com.movie.payment_service.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.movie.payment_service.config.SepayProperties;
import com.movie.payment_service.dto.CreatePaymentRequest;
import com.movie.payment_service.dto.MockPayRequest;
import com.movie.payment_service.dto.PaymentResponse;
import com.movie.payment_service.dto.ReturnResponse;
import com.movie.payment_service.dto.VnpayResult;
import com.movie.payment_service.service.MockGatewayService;
import com.movie.payment_service.service.PaymentService;
import com.movie.payment_service.sepay.SepayWebhookVerifier;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/v1/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;
    private final MockGatewayService mockGatewayService;
    private final SepayProperties sepay;
    private final com.fasterxml.jackson.databind.ObjectMapper objectMapper;

    @PostMapping({"/vnpay", "/checkout"})
    public ResponseEntity<PaymentResponse> create(@RequestHeader("X-User-Id") String userId,
                                                  @RequestHeader(value = "X-User-Name", required = false) String userName,
                                                  @Valid @RequestBody CreatePaymentRequest request,
                                                  HttpServletRequest http) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(paymentService.create(userId, userName, request.bookingId(), clientIp(http)));
    }

    @GetMapping("/booking/{bookingId}")
    public PaymentResponse latest(@RequestHeader("X-User-Id") String userId, @PathVariable String bookingId) {
        return paymentService.latestForBooking(userId, bookingId);
    }

    @GetMapping("/vnpay/ipn")
    public VnpayResult ipn(@RequestParam Map<String, String> params) {
        try {
            return paymentService.handleCallback(params, "IPN");
        } catch (OptimisticLockingFailureException e) {
            return VnpayResult.of("02", "Order already confirmed", null, params.get("vnp_TxnRef"), null, null);
        } catch (RuntimeException e) {
            log.error("PAYMENT_ERROR kind=ipn txnRef={} error={}", params.get("vnp_TxnRef"), e.getMessage());
            return VnpayResult.of("99", "Unknow error", null, params.get("vnp_TxnRef"), null, null);
        }
    }

    @GetMapping("/vnpay/return")
    public ReturnResponse vnpayReturn(@RequestParam Map<String, String> params) {
        try {
            return ReturnResponse.from(paymentService.handleCallback(params, "RETURN"));
        } catch (OptimisticLockingFailureException e) {
            return ReturnResponse.from(paymentService.handleCallback(params, "RETURN"));
        }
    }

    @PostMapping("/sepay/ipn")
    public ResponseEntity<Map<String, Object>> sepayIpn(@RequestHeader(value = "X-Secret-Key", required = false) String secret,
                                                        @RequestBody JsonNode body) {
        if (sepay.ipnSecret() == null || sepay.ipnSecret().isBlank() || secret == null
                || !java.security.MessageDigest.isEqual(sepay.ipnSecret().getBytes(java.nio.charset.StandardCharsets.UTF_8),
                secret.getBytes(java.nio.charset.StandardCharsets.UTF_8))) {
            log.error("PAYMENT_ERROR kind=checksum source=IPN provider=SEPAY txnRef={}", body.path("order").path("order_invoice_number").asText(""));
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("success", false));
        }
        try {
            return ResponseEntity.ok(Map.of("success", paymentService.handleSepayIpn(body)));
        } catch (OptimisticLockingFailureException e) {
            return ResponseEntity.ok(Map.of("success", true));
        } catch (RuntimeException e) {
            log.error("PAYMENT_ERROR kind=ipn provider=SEPAY error={}", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("success", false));
        }
    }

    @PostMapping("/sepay/webhook")
    public ResponseEntity<Map<String, Object>> sepayWebhook(@RequestHeader(value = "X-SePay-Signature", required = false) String signature,
                                                            @RequestHeader(value = "X-SePay-Timestamp", required = false) String timestamp,
                                                            @RequestBody byte[] raw) {
        boolean signed = sepay.webhookSecret() != null && !sepay.webhookSecret().isBlank();
        if (signed && !SepayWebhookVerifier.verify(sepay.webhookSecret(), signature, timestamp, raw, java.time.Instant.now().getEpochSecond())) {
            log.error("PAYMENT_ERROR kind=checksum source=WEBHOOK provider=SEPAY");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("success", false));
        }
        try {
            paymentService.handleSepayWebhook(objectMapper.readTree(raw), signed);
            return ResponseEntity.ok(Map.of("success", true));
        } catch (OptimisticLockingFailureException e) {
            return ResponseEntity.ok(Map.of("success", true));
        } catch (Exception e) {
            log.error("PAYMENT_ERROR kind=webhook provider=SEPAY error={}", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("success", false));
        }
    }

    @GetMapping("/sepay/return")
    public ReturnResponse sepayReturn(@RequestHeader("X-User-Id") String userId,
                                      @RequestParam String txnRef,
                                      @RequestParam(defaultValue = "success") String result) {
        try {
            return paymentService.handleSepayReturn(userId, txnRef, result);
        } catch (OptimisticLockingFailureException e) {
            return paymentService.handleSepayReturn(userId, txnRef, result);
        }
    }

    @GetMapping("/mock/order")
    public Map<String, Object> mockOrder(@RequestParam("q") String query) {
        return mockGatewayService.describe(query);
    }

    @PostMapping("/mock/pay")
    public Map<String, String> mockPay(@Valid @RequestBody MockPayRequest request) {
        return mockGatewayService.pay(request.query(), request.outcome());
    }

    private static String clientIp(HttpServletRequest request) {
        String ip = request.getRemoteAddr();
        return ip == null || ip.contains(":") ? "127.0.0.1" : ip;
    }
}
