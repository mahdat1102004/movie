package com.movie.payment_service.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.movie.payment_service.exception.BadRequestException;
import com.movie.payment_service.exception.ConflictException;
import com.movie.payment_service.exception.ForbiddenException;
import com.movie.payment_service.exception.NotFoundException;
import com.movie.payment_service.exception.ServiceUnavailableException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.util.Map;
import java.util.function.Supplier;

@Component
@RequiredArgsConstructor
public class BookingClient {

    private final RestClient bookingRestClient;
    private final ObjectMapper objectMapper;

    public BookingInfo get(String bookingId) {
        return call(() -> bookingRestClient.get().uri("/{id}", bookingId).retrieve().body(BookingInfo.class));
    }

    public BookingInfo startPayment(String bookingId, String userId, String txnRef) {
        return call(() -> bookingRestClient.post().uri("/{id}/payment-start", bookingId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("userId", userId, "txnRef", txnRef))
                .retrieve().body(BookingInfo.class));
    }

    public BookingInfo manualConfirm(String bookingId, String txnRef, String actor) {
        return call(() -> bookingRestClient.post().uri("/{id}/manual-confirm", bookingId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(txnRef == null ? Map.of("actor", actor) : Map.of("actor", actor, "txnRef", txnRef))
                .retrieve().body(BookingInfo.class));
    }

    private <T> T call(Supplier<T> request) {
        try {
            T body = request.get();
            if (body == null) throw new ServiceUnavailableException("booking-service không trả dữ liệu");
            return body;
        } catch (RestClientResponseException e) {
            String message = messageOf(e.getResponseBodyAsString());
            int code = e.getStatusCode().value();
            if (code == 404) throw new NotFoundException(message == null ? "Không tìm thấy đơn đặt vé" : message);
            if (code == 403) throw new ForbiddenException(message == null ? "Bạn không có quyền với đơn này" : message);
            if (code == 409) throw new ConflictException(message == null ? "Đơn vừa thay đổi" : message);
            if (code >= 400 && code < 500) throw new BadRequestException(message == null ? "Đơn không hợp lệ" : message);
            throw new ServiceUnavailableException("booking-service đang lỗi, vui lòng thử lại sau");
        } catch (RestClientException e) {
            throw new ServiceUnavailableException("Không kết nối được booking-service");
        }
    }

    private String messageOf(String body) {
        try {
            JsonNode node = objectMapper.readTree(body);
            if (node.hasNonNull("error")) return node.get("error").asText();
            if (node.hasNonNull("message")) return node.get("message").asText();
        } catch (Exception ignored) {
        }
        return null;
    }
}
