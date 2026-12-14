package com.movie.catalog_service.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public record CloneCinemaRequest(
        @NotBlank(message = "Chọn rạp mẫu để nhân bản") String sourceCinemaId,
        Boolean copyShowtimes,
        @Min(value = 1, message = "Tối thiểu 1 ngày") @Max(value = 30, message = "Tối đa 30 ngày") Integer days
) {
}
