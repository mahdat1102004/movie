package com.movie.payment_service.sepay;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.movie.payment_service.config.SepayProperties;
import com.movie.payment_service.entity.Payment;
import com.movie.payment_service.vnpay.VnpayGateway;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Slf4j
public class SepayApiGateway implements VnpayGateway {

    private static final Set<String> PAID = Set.of("CAPTURED", "PAID", "COMPLETED", "SUCCESS", "APPROVED", "AUTHORIZED");
    private static final Set<String> FAILED = Set.of("CANCELLED", "CANCELED", "FAILED", "DECLINED", "EXPIRED", "VOIDED", "VOID", "ERROR");

    private final SepayProperties props;
    private final RestClient restClient;
    private final ObjectMapper mapper;

    public SepayApiGateway(SepayProperties props, RestClient restClient, ObjectMapper mapper) {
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
        String body;
        try {
            body = restClient.get().uri(props.apiUrl() + "/order/detail/{id}", payment.getTxnRef())
                    .header(HttpHeaders.AUTHORIZATION, auth())
                    .accept(MediaType.APPLICATION_JSON)
                    .retrieve().body(String.class);
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().value() == 404) {
                return new QueryResult(true, "91", null, null, null, null, null, "SePay chưa có đơn này");
            }
            return QueryResult.error("SePay trả lỗi " + e.getStatusCode().value() + ": " + shorten(e.getResponseBodyAsString()));
        } catch (RuntimeException e) {
            return QueryResult.error("Không gọi được SePay: " + e.getMessage());
        }
        try {
            OrderState state = parse(mapper.readTree(body == null ? "{}" : body));
            log.info("SEPAY_QUERY txnRef={} orderStatus={} txnStatus={} transactionId={}", payment.getTxnRef(),
                    state.orderStatus(), state.transactionStatus(), state.transactionId());
            if (!state.found()) {
                return new QueryResult(true, "91", null, null, null, null, null, "SePay chưa có đơn này");
            }
            String status = state.paid() ? "00" : state.failed() ? "02" : "01";
            return new QueryResult(true, "00", status, state.transactionId(), state.paymentMethod(), null,
                    state.amount(), "SePay: " + state.orderStatus());
        } catch (Exception e) {
            return QueryResult.error("Không đọc được phản hồi SePay: " + e.getMessage());
        }
    }

    @Override
    public RefundResult refund(Payment payment, String actor, String reason) {
        try {
            String body = restClient.post().uri(props.apiUrl() + "/order/voidTransaction")
                    .header(HttpHeaders.AUTHORIZATION, auth())
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(Map.of("order_invoice_number", payment.getTxnRef()))
                    .retrieve()
                    .onStatus(HttpStatusCode::isError, (req, res) -> {
                        throw new IllegalStateException("SePay trả lỗi " + res.getStatusCode().value() + ": "
                                + shorten(new String(res.getBody().readAllBytes(), StandardCharsets.UTF_8)));
                    })
                    .body(String.class);
            log.info("SEPAY_VOID txnRef={} actor={} response={}", payment.getTxnRef(), actor, shorten(body));
            return new RefundResult(true, "00", "SePay đã hủy giao dịch, tiền được hoàn về khách", "VOID-" + payment.getTxnRef());
        } catch (RuntimeException e) {
            return new RefundResult(false, "ERR", e.getMessage(), null);
        }
    }

    public static OrderState parse(JsonNode root) {
        JsonNode order = first(root, "order", "data");
        if (order != null && order.has("order")) order = order.get("order");
        if (order == null || order.isMissingNode() || order.isNull()) order = root;
        String orderStatus = text(order, "order_status", "status");
        JsonNode txn = firstTransaction(root, order);
        String txnStatus = txn == null ? null : text(txn, "transaction_status", "status");
        String txnId = txn == null ? null : text(txn, "transaction_id", "id");
        String method = txn == null ? null : text(txn, "payment_method");
        Long amount = amount(text(order, "order_amount", "amount"));
        boolean found = orderStatus != null || text(order, "order_invoice_number") != null;
        String os = orderStatus == null ? "" : orderStatus.toUpperCase(Locale.ROOT);
        String ts = txnStatus == null ? "" : txnStatus.toUpperCase(Locale.ROOT);
        boolean paid = PAID.contains(os) || PAID.contains(ts);
        boolean failed = !paid && (FAILED.contains(os) || FAILED.contains(ts));
        return new OrderState(found, paid, failed, orderStatus, txnStatus, txnId, method, amount);
    }

    private static JsonNode firstTransaction(JsonNode root, JsonNode order) {
        for (JsonNode n : new JsonNode[]{order, root, root.path("data")}) {
            if (n == null) continue;
            JsonNode t = n.get("transactions");
            if (t != null && t.isArray() && !t.isEmpty()) {
                for (JsonNode item : t) {
                    String s = text(item, "transaction_status", "status");
                    if (s != null && PAID.contains(s.toUpperCase(Locale.ROOT))) return item;
                }
                return t.get(0);
            }
            JsonNode one = n.get("transaction");
            if (one != null && one.isObject()) return one;
        }
        return null;
    }

    private static JsonNode first(JsonNode n, String... keys) {
        for (String k : keys) {
            JsonNode v = n.get(k);
            if (v != null && v.isObject()) return v;
        }
        return null;
    }

    private static String text(JsonNode n, String... keys) {
        for (String k : keys) {
            JsonNode v = n.get(k);
            if (v != null && !v.isNull() && !v.isContainerNode() && !v.asText().isBlank()) return v.asText();
        }
        return null;
    }

    static Long amount(String v) {
        if (v == null) return null;
        try {
            return new BigDecimal(v.trim()).longValue();
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String auth() {
        String raw = props.merchantId() + ":" + props.secretKey();
        return "Basic " + Base64.getEncoder().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }

    private static String shorten(String s) {
        if (s == null) return "";
        return s.length() > 300 ? s.substring(0, 300) : s;
    }

    public record OrderState(boolean found, boolean paid, boolean failed, String orderStatus, String transactionStatus,
                             String transactionId, String paymentMethod, Long amount) {
    }
}
