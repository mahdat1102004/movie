package com.movie.catalog_service.dto.request;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.time.LocalDateTime;

public record ShowtimeRequest(
        @NotBlank(message = "Mã phim không được để trống") String movieId,
        @NotBlank(message = "Mã phòng không được để trống") String roomId,
        @NotNull(message = "Giờ chiếu không được để trống")
        @Future(message = "Giờ chiếu phải ở tương lai") LocalDateTime startTime,
        @NotNull(message = "Giá vé không được để trống")
        @Min(value = 10000, message = "Giá vé tối thiểu 10.000đ") Long basePrice,
        @Pattern(regexp = "2D|3D|IMAX", message = "Định dạng chỉ nhận 2D, 3D hoặc IMAX") String format
) {
}
