package com.movie.payment_service.sepay;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.movie.payment_service.config.SepayProperties;
import com.movie.payment_service.entity.Payment;
import com.movie.payment_service.vnpay.VnpayGateway;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.time.format.DateTimeFormatter;
import java.util.Locale;

@Slf4j
public class SepayTransferGateway implements VnpayGateway {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final SepayProperties props;
    private final RestClient restClient;
    private final ObjectMapper mapper;

    public SepayTransferGateway(SepayProperties props, RestClient restClient, ObjectMapper mapper) {
        this.props = props;
        this.restClient = restClient;
        this.mapper = mapper;
    }

    @Override
    public String name() {
        return "SePay";
    }

    @Override
    public QueryResult query(Payment payment) {
        if (props.apiToken() == null || props.apiToken().isBlank()) {
            return QueryResult.error("Chưa cấu hình SEPAY_API_TOKEN");
        }
        String from = payment.getCreatedAt().minusHours(1).format(DATE);
        String body;
        try {
            body = restClient.get()
                    .uri(props.userApiUrl() + "/v2/transactions?q={q}&transfer_type=in&transaction_date_from={from}&per_page=50",
                            payment.getTxnRef(), from)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + props.apiToken())
                    .accept(MediaType.APPLICATION_JSON)
                    .retrieve().body(String.class);
        } catch (RestClientResponseException e) {
            return QueryResult.error("SePay trả lỗi " + e.getStatusCode().value() + ": " + shorten(e.getResponseBodyAsString()));
        } catch (RuntimeException e) {
            return QueryResult.error("Không gọi được SePay: " + e.getMessage());
        }
        try {
            JsonNode match = find(mapper.readTree(body == null ? "{}" : body), payment.getTxnRef());
            if (match == null) {
                return new QueryResult(true, "91", null, null, null, null, null, "Chưa thấy khoản chuyển khoản nào");
            }
            long amount = match.path("amount_in").asLong(-1);
            String ref = text(match, "reference_number", "id");
            log.info("SEPAY_QUERY txnRef={} found ref={} amount={}", payment.getTxnRef(), ref, amount);
            if (amount != payment.getAmount()) {
                return new QueryResult(true, "00", "01", ref, text(match, "bank_brand_name"), null, amount,
                        "Có khoản chuyển " + amount + " nhưng đơn cần " + payment.getAmount());
            }
            return new QueryResult(true, "00", "00", ref, text(match, "bank_brand_name"), null, amount, "Đã nhận chuyển khoản");
        } catch (Exception e) {
            return QueryResult.error("Không đọc được phản hồi SePay: " + e.getMessage());
        }
    }

    @Override
    public RefundResult refund(Payment payment, String actor, String reason) {
        return new RefundResult(false, "MANUAL",
                "Chuyển khoản ngân hàng không hoàn tự động được, admin cần chuyển trả " + payment.getAmount()
                        + "đ cho khách rồi đóng sự cố kèm ghi chú", null);
    }

    static JsonNode find(JsonNode root, String code) {
        JsonNode data = root.path("data");
        if (!data.isArray()) return null;
        String upper = code.toUpperCase(Locale.ROOT);
        for (JsonNode t : data) {
            if (!"in".equalsIgnoreCase(t.path("transfer_type").asText("in"))) continue;
            String c = t.path("code").asText("");
            String content = t.path("transaction_content").asText("");
            if (upper.equalsIgnoreCase(c) || content.toUpperCase(Locale.ROOT).contains(upper)) return t;
        }
        return null;
    }

    private static String text(JsonNode n, String... keys) {
        for (String k : keys) {
            JsonNode v = n.get(k);
            if (v != null && !v.isNull() && !v.asText().isBlank()) return v.asText();
        }
        return null;
    }

    private static String shorten(String s) {
        if (s == null) return "";
        return s.length() > 300 ? s.substring(0, 300) : s;
    }
}
