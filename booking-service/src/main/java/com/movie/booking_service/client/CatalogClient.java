package com.movie.booking_service.client;

import com.movie.booking_service.exception.ResourceNotFoundException;
import com.movie.booking_service.exception.ServiceUnavailableException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.function.Supplier;

@Component
@RequiredArgsConstructor
public class CatalogClient {

    private final RestClient catalogRestClient;

    public ShowtimeInfo getShowtime(String showtimeId) {
        return call("suất chiếu", showtimeId, () -> catalogRestClient.get()
                .uri("/showtimes/{id}", showtimeId)
                .retrieve()
                .body(ShowtimeInfo.class));
    }

    public SeatMapInfo getSeatMap(String roomId) {
        return call("phòng", roomId, () -> catalogRestClient.get()
                .uri("/rooms/{id}/seats", roomId)
                .retrieve()
                .body(SeatMapInfo.class));
    }

    private static <T> T call(String what, String id, Supplier<T> request) {
        try {
            T body = request.get();
            if (body == null) throw new ResourceNotFoundException(what, id);
            return body;
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode() == HttpStatus.NOT_FOUND) throw new ResourceNotFoundException(what, id);
            throw new ServiceUnavailableException("Catalog service trả lỗi " + e.getStatusCode().value());
        } catch (RestClientException e) {
            throw new ServiceUnavailableException("Không kết nối được catalog-service");
        }
    }
}
