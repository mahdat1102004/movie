package com.movie.payment_service.vnpay;

import com.movie.payment_service.config.VnpayProperties;
import com.movie.payment_service.entity.Payment;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Slf4j
@RequiredArgsConstructor
public class VnpayApiGateway implements VnpayGateway {

    private final VnpayProperties props;
    private final RestClient restClient;
    private final Clock clock;

    @Override
    public QueryResult query(Payment payment) {
        String requestId = requestId();
        String createDate = VnpayDates.format(LocalDateTime.now(clock));
        String orderInfo = "Tra cuu giao dich " + payment.getTxnRef();
        Map<String, String> body = new LinkedHashMap<>();
        body.put("vnp_RequestId", requestId);
        body.put("vnp_Version", props.version());
        body.put("vnp_Command", "querydr");
        body.put("vnp_TmnCode", props.tmnCode());
        body.put("vnp_TxnRef", payment.getTxnRef());
        body.put("vnp_OrderInfo", orderInfo);
        body.put("vnp_TransactionDate", payment.getCreateDate());
        body.put("vnp_CreateDate", createDate);
        body.put("vnp_IpAddr", props.serverIp());
        body.put("vnp_SecureHash", VnpaySigner.pipeHash(props.hashSecret(), requestId, props.version(), "querydr",
                props.tmnCode(), payment.getTxnRef(), payment.getCreateDate(), createDate, props.serverIp(), orderInfo));
        Map<String, Object> res;
        try {
            res = post(body);
        } catch (RuntimeException e) {
            return QueryResult.error("Không gọi được VNPay: " + e.getMessage());
        }
        if (res == null) return QueryResult.error("VNPay không trả dữ liệu");
        String expected = VnpaySigner.pipeHash(props.hashSecret(), s(res, "vnp_ResponseId"), s(res, "vnp_Command"),
                s(res, "vnp_ResponseCode"), s(res, "vnp_Message"), s(res, "vnp_TmnCode"), s(res, "vnp_TxnRef"),
                s(res, "vnp_Amount"), s(res, "vnp_BankCode"), s(res, "vnp_PayDate"), s(res, "vnp_TransactionNo"),
                s(res, "vnp_TransactionType"), s(res, "vnp_TransactionStatus"), s(res, "vnp_OrderInfo"),
                s(res, "vnp_PromotionCode"), s(res, "vnp_PromotionAmount"));
        String provided = s(res, "vnp_SecureHash");
        if (provided != null && !provided.isEmpty() && !expected.equalsIgnoreCase(provided)) {
            return QueryResult.error("Sai chữ ký phản hồi querydr");
        }
        String amount = s(res, "vnp_Amount");
        return new QueryResult(true, s(res, "vnp_ResponseCode"), s(res, "vnp_TransactionStatus"),
                s(res, "vnp_TransactionNo"), s(res, "vnp_BankCode"), s(res, "vnp_PayDate"),
                amount == null || amount.isBlank() ? null : Long.parseLong(amount) / 100, s(res, "vnp_Message"));
    }

    @Override
    public RefundResult refund(Payment payment, String actor, String reason) {
        String requestId = requestId();
        String createDate = VnpayDates.format(LocalDateTime.now(clock));
        String amount = String.valueOf(payment.getAmount() * 100);
        String orderInfo = "Hoan tien giao dich " + payment.getTxnRef();
        String createBy = actor == null || actor.isBlank() ? "system" : actor;
        String transactionNo = payment.getTransactionNo() == null ? "" : payment.getTransactionNo();
        Map<String, String> body = new LinkedHashMap<>();
        body.put("vnp_RequestId", requestId);
        body.put("vnp_Version", props.version());
        body.put("vnp_Command", "refund");
        body.put("vnp_TmnCode", props.tmnCode());
        body.put("vnp_TransactionType", "02");
        body.put("vnp_TxnRef", payment.getTxnRef());
        body.put("vnp_Amount", amount);
        body.put("vnp_OrderInfo", orderInfo);
        body.put("vnp_TransactionNo", transactionNo);
        body.put("vnp_TransactionDate", payment.getCreateDate());
        body.put("vnp_CreateBy", createBy);
        body.put("vnp_CreateDate", createDate);
        body.put("vnp_IpAddr", props.serverIp());
        body.put("vnp_SecureHash", VnpaySigner.pipeHash(props.hashSecret(), requestId, props.version(), "refund",
                props.tmnCode(), "02", payment.getTxnRef(), amount, transactionNo, payment.getCreateDate(),
                createBy, createDate, props.serverIp(), orderInfo));
        try {
            Map<String, Object> res = post(body);
            if (res == null) return new RefundResult(false, "ERR", "VNPay không trả dữ liệu", null);
            String code = s(res, "vnp_ResponseCode");
            return new RefundResult("00".equals(code), code, s(res, "vnp_Message"), s(res, "vnp_TransactionNo"));
        } catch (RuntimeException e) {
            return new RefundResult(false, "ERR", "Không gọi được VNPay: " + e.getMessage(), null);
        }
    }

    private Map<String, Object> post(Map<String, String> body) {
        return restClient.post().uri(props.apiUrl()).contentType(MediaType.APPLICATION_JSON).body(body)
                .retrieve().body(new ParameterizedTypeReference<>() {
                });
    }

    private static String requestId() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    private static String s(Map<String, Object> map, String key) {
        Object v = map.get(key);
        return v == null ? "" : String.valueOf(v);
    }
}
