package com.movie.auth_service.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

import java.util.Map;

@Getter
public class ApiException extends RuntimeException {
    private final HttpStatus status;
    private final Map<String, String> fields;
    private final Long retryAfterSeconds;

    public ApiException(HttpStatus status, String message) {
        this(status, message, Map.of(), null);
    }

    public ApiException(HttpStatus status, String message, Map<String, String> fields, Long retryAfterSeconds) {
        super(message);
        this.status = status;
        this.fields = fields;
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public static ApiException field(String field, String message) {
        return new ApiException(HttpStatus.CONFLICT, message, Map.of(field, message), null);
    }

    public static ApiException tooMany(String message, long retryAfterSeconds) {
        return new ApiException(HttpStatus.TOO_MANY_REQUESTS, message, Map.of(), retryAfterSeconds);
    }
}
