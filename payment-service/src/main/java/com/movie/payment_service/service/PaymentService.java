package com.movie.payment_service.service;

import com.movie.payment_service.client.BookingClient;
import com.movie.payment_service.client.BookingInfo;
import com.fasterxml.jackson.databind.JsonNode;
import com.movie.payment_service.config.SepayProperties;
import com.movie.payment_service.config.VnpayProperties;
import com.movie.payment_service.dto.ReturnResponse;
import com.movie.payment_service.dto.PaymentResponse;
import com.movie.payment_service.dto.VnpayResult;
import com.movie.payment_service.entity.IncidentType;
import com.movie.payment_service.entity.Payment;
import com.movie.payment_service.entity.PaymentStatus;
import com.movie.payment_service.exception.BadRequestException;
import com.movie.payment_service.exception.ForbiddenException;
import com.movie.payment_service.exception.NotFoundException;
import com.movie.payment_service.messaging.Messaging;
import com.movie.payment_service.messaging.PaymentEventPublisher;
import com.movie.payment_service.repository.PaymentRepository;
import com.movie.payment_service.sepay.SepayApiGateway;
import com.movie.payment_service.sepay.SepayCheckout;
import com.movie.payment_service.vnpay.VnpayGateway;
import com.movie.payment_service.vnpay.VnpayDates;
import com.movie.payment_service.vnpay.VnpaySigner;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final PaymentRepository paymentRepository;
    private final BookingClient bookingClient;
    private final VnpayProperties vnpay;
    private final SepayProperties sepay;
    private final SepayCheckout sepayCheckout;
    private final VnpayGateway gateway;
    private final PaymentEventPublisher publisher;
    private final IncidentService incidentService;
    private final Clock clock;

    @Transactional
    public PaymentResponse create(String userId, String userName, String bookingId, String clientIp) {
        LocalDateTime now = LocalDateTime.now(clock);
        for (Payment p : paymentRepository.findByBookingIdOrderByCreatedAtDesc(bookingId)) {
            if (!p.getUserId().equals(userId)) throw new ForbiddenException("Bạn không có quyền thanh toán đơn này");
            if (p.getStatus() == PaymentStatus.SUCCESS) throw new BadRequestException("Đơn này đã được thanh toán");
            if (p.getStatus() == PaymentStatus.PENDING && p.getExpiresAt() != null && p.getExpiresAt().isAfter(now.plusMinutes(1))) {
                return response(p);
            }
        }
        String txnRef = newTxnRef(now);
        BookingInfo booking = bookingClient.startPayment(bookingId, userId, txnRef);
        if (!"PAYING".equals(booking.status())) {
            throw new BadRequestException("PAID".equals(booking.status())
                    ? "Đơn này đã được thanh toán" : "Đơn đã hết hạn hoặc đã hủy, vui lòng chọn ghế lại");
        }
        if (booking.totalPrice() == null || booking.totalPrice() <= 0) {
            throw new BadRequestException("Số tiền của đơn không hợp lệ");
        }
        LocalDateTime expires = now.plusMinutes(vnpay.expireMinutes());
        if (booking.expiresAt() != null && booking.expiresAt().isBefore(expires)) expires = booking.expiresAt();
        String createDate = VnpayDates.format(now);
        String orderInfo = "Thanh toan ve xem phim don " + bookingId.substring(0, 8).toUpperCase();
        if (sepay.transferConfigured()) {
            String code = newTransferCode();
            Payment payment = Payment.builder()
                    .txnRef(code)
                    .bookingId(bookingId)
                    .userId(userId)
                    .userName(userName == null || userName.isBlank() ? booking.userName() : userName)
                    .amount(booking.totalPrice())
                    .status(PaymentStatus.PENDING)
                    .mode("SEPAY_QR")
                    .orderInfo(code)
                    .payUrl(qrUrl(code, booking.totalPrice()))
                    .createDate(createDate)
                    .expiresAt(expires)
                    .createdAt(now)
                    .updatedAt(now)
                    .build();
            paymentRepository.save(payment);
            log.info("PAYMENT_CREATED bookingId={} txnRef={} amount={} mode=SEPAY_QR", bookingId, code, booking.totalPrice());
            return response(payment);
        }
        if (sepay.configured()) {
            Payment payment = Payment.builder()
                    .txnRef(txnRef)
                    .bookingId(bookingId)
                    .userId(userId)
                    .userName(userName == null || userName.isBlank() ? booking.userName() : userName)
                    .amount(booking.totalPrice())
                    .status(PaymentStatus.PENDING)
                    .mode(sepay.modeName())
                    .orderInfo(orderInfo)
                    .payUrl(sepay.checkoutUrl())
                    .createDate(createDate)
                    .expiresAt(expires)
                    .createdAt(now)
                    .updatedAt(now)
                    .build();
            paymentRepository.save(payment);
            log.info("PAYMENT_CREATED bookingId={} txnRef={} amount={} mode={}", bookingId, txnRef, booking.totalPrice(), sepay.modeName());
            return response(payment);
        }

        Map<String, String> params = new LinkedHashMap<>();
        params.put("vnp_Version", vnpay.version());
        params.put("vnp_Command", "pay");
        params.put("vnp_TmnCode", vnpay.terminal());
        params.put("vnp_Amount", String.valueOf(booking.totalPrice() * 100));
        params.put("vnp_CurrCode", "VND");
        params.put("vnp_TxnRef", txnRef);
        params.put("vnp_OrderInfo", orderInfo);
        params.put("vnp_OrderType", "other");
        params.put("vnp_Locale", "vn");
        params.put("vnp_ReturnUrl", vnpay.returnUrl());
        params.put("vnp_IpAddr", clientIp == null || clientIp.isBlank() ? vnpay.serverIp() : clientIp);
        params.put("vnp_CreateDate", createDate);
        params.put("vnp_ExpireDate", VnpayDates.format(expires));
        String base = vnpay.mock() ? vnpay.mockPageUrl() : vnpay.payUrl();

        Payment payment = Payment.builder()
                .txnRef(txnRef)
                .bookingId(bookingId)
                .userId(userId)
                .userName(userName == null || userName.isBlank() ? booking.userName() : userName)
                .amount(booking.totalPrice())
                .status(PaymentStatus.PENDING)
                .mode(vnpay.modeName())
                .orderInfo(orderInfo)
                .payUrl(base + "?" + VnpaySigner.signedQuery(vnpay.secret(), params))
                .createDate(createDate)
                .expiresAt(expires)
                .createdAt(now)
                .updatedAt(now)
                .build();
        paymentRepository.save(payment);
        log.info("PAYMENT_CREATED bookingId={} txnRef={} amount={} mode={}", bookingId, txnRef, booking.totalPrice(), vnpay.modeName());
        return PaymentResponse.from(payment);
    }

    private PaymentResponse response(Payment p) {
        if ("SEPAY_QR".equals(p.getMode())) {
            Map<String, Object> transfer = new LinkedHashMap<>();
            transfer.put("bankName", sepay.bankName());
            transfer.put("accountNumber", sepay.bankAccount());
            transfer.put("accountHolder", sepay.accountHolder());
            transfer.put("amount", p.getAmount());
            transfer.put("content", p.getTxnRef());
            transfer.put("qrUrl", p.getPayUrl());
            return PaymentResponse.from(p, null, transfer);
        }
        if (p.getMode() != null && p.getMode().startsWith("SEPAY") && sepay.configured()) {
            return PaymentResponse.from(p, sepayCheckout.formFields(p));
        }
        return PaymentResponse.from(p);
    }

    @Transactional
    public void handleSepayWebhook(JsonNode body, boolean trusted) {
        String type = body.path("transferType").asText("in");
        String code = body.path("code").asText("");
        String content = body.path("content").asText("");
        String ref = body.path("referenceCode").asText(body.path("id").asText(""));
        if (!"in".equalsIgnoreCase(type)) return;
        Payment payment = code.isBlank() ? null : paymentRepository.findByTxnRef(code.toUpperCase(java.util.Locale.ROOT)).orElse(null);
        if (payment == null) {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile(java.util.regex.Pattern.quote(sepay.codePrefix()) + "[A-Z0-9]{8}",
                    java.util.regex.Pattern.CASE_INSENSITIVE).matcher(content);
            if (m.find()) payment = paymentRepository.findByTxnRef(m.group().toUpperCase(java.util.Locale.ROOT)).orElse(null);
        }
        if (payment == null) {
            log.warn("SEPAY_WEBHOOK không khớp đơn nào code={} ref={} content={}", code, ref, content);
            return;
        }
        if (!trusted) {
            VnpayGateway.QueryResult q = gateway.query(payment);
            log.info("SEPAY_WEBHOOK không ký, tra lại SePay bookingId={} txnRef={} paid={} message={}", payment.getBookingId(),
                    payment.getTxnRef(), q.paid(), q.message());
            if (q.paid()) {
                applySuccess(payment, sepayRef(q.transactionNo()), q.bankCode(), null, "00", "00", "WEBHOOK");
            }
            return;
        }
        long amount = body.path("transferAmount").asLong(-1);
        if (amount != payment.getAmount()) {
            log.error("PAYMENT_ERROR kind=amount-mismatch source=WEBHOOK provider=SEPAY bookingId={} txnRef={} expected={} got={}",
                    payment.getBookingId(), payment.getTxnRef(), payment.getAmount(), amount);
            incidentService.open(IncidentType.AMOUNT_MISMATCH, payment,
                    "Khách chuyển " + amount + "đ, đơn cần " + payment.getAmount() + "đ (mã GD ngân hàng " + ref + ")", null);
            return;
        }
        applySuccess(payment, sepayRef(ref), body.path("gateway").asText(null), null, "00", "00", "WEBHOOK");
    }

    private String qrUrl(String code, long amount) {
        return sepay.qrUrl() + "?acc=" + java.net.URLEncoder.encode(sepay.bankAccount(), java.nio.charset.StandardCharsets.UTF_8)
                + "&bank=" + java.net.URLEncoder.encode(sepay.bankName(), java.nio.charset.StandardCharsets.UTF_8)
                + "&amount=" + amount + "&des=" + code + "&template=compact";
    }

    private String newTransferCode() {
        String chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
        for (int attempt = 0; attempt < 5; attempt++) {
            StringBuilder sb = new StringBuilder(sepay.codePrefix());
            for (int i = 0; i < 8; i++) sb.append(chars.charAt(RANDOM.nextInt(chars.length())));
            if (paymentRepository.findByTxnRef(sb.toString()).isEmpty()) return sb.toString();
        }
        throw new IllegalStateException("Không sinh được mã thanh toán");
    }

    @Transactional
    public boolean handleSepayIpn(JsonNode body) {
        String type = body.path("notification_type").asText("");
        JsonNode order = body.path("order");
        JsonNode txn = body.path("transaction");
        String txnRef = order.path("order_invoice_number").asText(null);
        Payment payment = txnRef == null ? null : paymentRepository.findByTxnRef(txnRef).orElse(null);
        if (payment == null) {
            log.error("PAYMENT_ERROR kind=unknown-order source=IPN provider=SEPAY txnRef={} type={}", txnRef, type);
            return false;
        }
        if (!"ORDER_PAID".equalsIgnoreCase(type)) {
            log.info("SEPAY_IPN bookingId={} txnRef={} type={} bỏ qua", payment.getBookingId(), txnRef, type);
            return true;
        }
        Long amount = SepayApiGateway.parse(body).amount();
        if (amount == null || amount.longValue() != payment.getAmount()) {
            log.error("PAYMENT_ERROR kind=amount-mismatch source=IPN provider=SEPAY bookingId={} txnRef={} expected={} got={}",
                    payment.getBookingId(), txnRef, payment.getAmount(), amount);
            incidentService.open(IncidentType.AMOUNT_MISMATCH, payment,
                    "SePay báo số tiền " + amount + " khác số tiền đơn " + payment.getAmount(), null);
            return true;
        }
        applySuccess(payment, sepayRef(txn.path("transaction_id").asText(null)), txn.path("payment_method").asText(null),
                null, "00", "00", "IPN");
        return true;
    }

    @Transactional
    public ReturnResponse handleSepayReturn(String userId, String txnRef, String result) {
        Payment payment = paymentRepository.findByTxnRef(txnRef)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy giao dịch"));
        if (!payment.getUserId().equals(userId)) throw new ForbiddenException("Bạn không có quyền xem giao dịch này");
        if (payment.getStatus() == PaymentStatus.PENDING) {
            VnpayGateway.QueryResult q = gateway.query(payment);
            if (q.paid()) {
                if (q.amount() != null && q.amount().longValue() != payment.getAmount()) {
                    incidentService.open(IncidentType.AMOUNT_MISMATCH, payment,
                            gateway.name() + " báo số tiền " + q.amount() + " khác số tiền đơn " + payment.getAmount(), null);
                } else {
                    applySuccess(payment, sepayRef(q.transactionNo()), q.bankCode(), null, "00", "00", "RETURN");
                }
            } else if (q.failed()) {
                applyFailure(payment, PaymentStatus.FAILED, q.responseCode(), q.transactionStatus(),
                        "Thanh toán không thành công", "RETURN");
            } else if ("cancel".equalsIgnoreCase(result)) {
                applyFailure(payment, PaymentStatus.FAILED, "24", null, describe("24"), "RETURN");
            } else if ("error".equalsIgnoreCase(result)) {
                applyFailure(payment, PaymentStatus.FAILED, "99", null, "Cổng thanh toán báo lỗi giao dịch", "RETURN");
            }
        }
        return new ReturnResponse(true, payment.getBookingId(), txnRef, statusForClient(payment), message(payment));
    }

    @Transactional
    public VnpayResult handleCallback(Map<String, String> params, String source) {
        String txnRef = params.get("vnp_TxnRef");
        if (!VnpaySigner.verify(vnpay.secret(), params)) {
            log.error("PAYMENT_ERROR kind=checksum source={} txnRef={}", source, txnRef);
            return VnpayResult.of("97", "Invalid signature", null, txnRef, "INVALID", "Chữ ký không hợp lệ");
        }
        Payment payment = txnRef == null ? null : paymentRepository.findByTxnRef(txnRef).orElse(null);
        if (payment == null) {
            log.error("PAYMENT_ERROR kind=unknown-order source={} txnRef={}", source, txnRef);
            return VnpayResult.of("01", "Order not found", null, txnRef, "INVALID", "Không tìm thấy giao dịch");
        }
        long amount = parseAmount(params.get("vnp_Amount"));
        if (amount != payment.getAmount() * 100) {
            log.error("PAYMENT_ERROR kind=amount-mismatch source={} bookingId={} txnRef={} expected={} got={}", source,
                    payment.getBookingId(), txnRef, payment.getAmount() * 100, amount);
            incidentService.open(IncidentType.AMOUNT_MISMATCH, payment,
                    "Cổng thanh toán báo số tiền " + amount / 100 + " khác số tiền đơn " + payment.getAmount(), null);
            return VnpayResult.of("04", "invalid amount", payment.getBookingId(), txnRef, "INVALID", "Sai số tiền");
        }
        boolean success = "00".equals(params.get("vnp_ResponseCode")) && "00".equals(params.get("vnp_TransactionStatus"));
        boolean changed;
        if (success) {
            changed = applySuccess(payment, params.get("vnp_TransactionNo"), params.get("vnp_BankCode"),
                    params.get("vnp_PayDate"), params.get("vnp_ResponseCode"), params.get("vnp_TransactionStatus"), source);
        } else {
            changed = applyFailure(payment, PaymentStatus.FAILED, params.get("vnp_ResponseCode"),
                    params.get("vnp_TransactionStatus"), describe(params.get("vnp_ResponseCode")), source);
        }
        String status = statusForClient(payment);
        if (!changed) {
            return VnpayResult.of("02", "Order already confirmed", payment.getBookingId(), txnRef, status, message(payment));
        }
        return VnpayResult.of("00", "Confirm Success", payment.getBookingId(), txnRef, status, message(payment));
    }

    @Transactional
    public boolean applySuccess(Payment payment, String transactionNo, String bankCode, String payDate,
                                String responseCode, String transactionStatus, String source) {
        PaymentStatus before = payment.getStatus();
        if (before != PaymentStatus.PENDING && before != PaymentStatus.FAILED && before != PaymentStatus.EXPIRED) {
            return false;
        }
        LocalDateTime now = LocalDateTime.now(clock);
        payment.setStatus(PaymentStatus.SUCCESS);
        payment.setTransactionNo(transactionNo);
        payment.setBankCode(bankCode);
        payment.setPayDate(payDate);
        payment.setResponseCode(responseCode);
        payment.setTransactionStatus(transactionStatus);
        LocalDateTime paidAt = VnpayDates.parse(payDate);
        payment.setPaidAt(paidAt == null ? now : paidAt);
        payment.setConfirmSource(source);
        payment.setLastError(null);
        payment.setUpdatedAt(now);
        paymentRepository.save(payment);
        log.info("PAYMENT_SUCCESS bookingId={} txnRef={} amount={} transactionNo={} source={} before={}", payment.getBookingId(),
                payment.getTxnRef(), payment.getAmount(), transactionNo, source, before);
        publisher.publishAfterCommit(Messaging.PAYMENT_SUCCEEDED, payment, source, null);
        return true;
    }

    @Transactional
    public boolean applyFailure(Payment payment, PaymentStatus status, String responseCode, String transactionStatus,
                                String reason, String source) {
        if (payment.getStatus() != PaymentStatus.PENDING) return false;
        LocalDateTime now = LocalDateTime.now(clock);
        payment.setStatus(status);
        payment.setResponseCode(responseCode);
        payment.setTransactionStatus(transactionStatus);
        payment.setLastError(reason);
        payment.setUpdatedAt(now);
        paymentRepository.save(payment);
        log.info("PAYMENT_FAILED bookingId={} txnRef={} status={} code={} source={} reason={}", payment.getBookingId(),
                payment.getTxnRef(), status, responseCode, source, reason);
        publisher.publishAfterCommit(Messaging.PAYMENT_FAILED, payment, source, reason);
        return true;
    }

    @Transactional
    public void markBookingConfirmed(String bookingId, String txnRef) {
        Payment payment = txnRef == null ? null : paymentRepository.findByTxnRef(txnRef).orElse(null);
        if (payment == null) {
            payment = paymentRepository.findByBookingIdOrderByCreatedAtDesc(bookingId).stream()
                    .filter(p -> p.getStatus() == PaymentStatus.SUCCESS).findFirst().orElse(null);
        }
        if (payment == null) {
            log.warn("Vé {} đã xác nhận nhưng không thấy giao dịch txnRef={}", bookingId, txnRef);
            return;
        }
        if (payment.getBookingConfirmedAt() == null) {
            payment.setBookingConfirmedAt(LocalDateTime.now(clock));
            payment.setUpdatedAt(LocalDateTime.now(clock));
            paymentRepository.save(payment);
        }
        incidentService.resolveRelated(List.of(IncidentType.STUCK_ORDER), payment.getTxnRef(), bookingId,
                IncidentService.SYSTEM, "Tự đóng: vé đã được xác nhận");
    }

    @Transactional(readOnly = true)
    public PaymentResponse latestForBooking(String userId, String bookingId) {
        Payment p = paymentRepository.findByBookingIdOrderByCreatedAtDesc(bookingId).stream().findFirst()
                .orElseThrow(() -> new NotFoundException("Đơn chưa có giao dịch thanh toán"));
        if (!p.getUserId().equals(userId)) throw new ForbiddenException("Bạn không có quyền xem giao dịch này");
        return response(p);
    }

    public static String statusForClient(Payment p) {
        return switch (p.getStatus()) {
            case SUCCESS, REFUND_PENDING, REFUNDED, REFUND_FAILED -> "SUCCESS";
            case PENDING -> "PENDING";
            default -> "FAILED";
        };
    }

    private static String message(Payment p) {
        return switch (p.getStatus()) {
            case SUCCESS -> "Thanh toán thành công";
            case PENDING -> "Đang chờ cổng thanh toán xác nhận";
            case REFUND_PENDING, REFUNDED, REFUND_FAILED -> "Đã nhận tiền, đơn đang được hoàn tiền";
            default -> p.getLastError() == null ? "Thanh toán không thành công" : p.getLastError();
        };
    }

    public static String describe(String code) {
        if (code == null) return "Không rõ kết quả";
        return switch (code) {
            case "00" -> "Giao dịch thành công";
            case "07" -> "Giao dịch bị nghi ngờ gian lận";
            case "09" -> "Thẻ chưa đăng ký Internet Banking";
            case "10" -> "Xác thực thông tin thẻ sai quá 3 lần";
            case "11" -> "Hết hạn chờ thanh toán";
            case "12" -> "Thẻ bị khóa";
            case "13" -> "Sai mật khẩu OTP";
            case "24" -> "Khách hủy giao dịch";
            case "51" -> "Tài khoản không đủ số dư";
            case "65" -> "Vượt hạn mức giao dịch trong ngày";
            case "75" -> "Ngân hàng đang bảo trì";
            case "79" -> "Nhập sai mật khẩu thanh toán quá số lần quy định";
            default -> "Giao dịch thất bại (mã " + code + ")";
        };
    }

    public static String sepayRef(String transactionId) {
        return transactionId == null || transactionId.isBlank() ? null : "SEPAY-" + transactionId;
    }

    private static long parseAmount(String value) {
        try {
            return value == null ? -1 : Long.parseLong(value);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private static String newTxnRef(LocalDateTime now) {
        return now.format(java.time.format.DateTimeFormatter.ofPattern("yyMMddHHmmss")) + String.format("%06d", RANDOM.nextInt(1_000_000));
    }
}
