package com.movie.booking_service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record HoldSeatsRequest(
        @NotBlank(message = "Thiếu suất chiếu") String showtimeId,
        @NotEmpty(message = "Vui lòng chọn ít nhất 1 ghế") List<@NotBlank String> seatIds
) {
}
