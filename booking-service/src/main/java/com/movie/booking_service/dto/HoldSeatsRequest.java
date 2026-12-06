package com.movie.booking_service.dto;

import com.movie.booking_service.entity.TicketType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;
import java.util.Map;

public record HoldSeatsRequest(
        @NotBlank(message = "Thiếu suất chiếu") String showtimeId,
        @NotEmpty(message = "Vui lòng chọn ít nhất 1 ghế") List<@NotBlank String> seatIds,
        Map<TicketType, Integer> tickets
) {
    public HoldSeatsRequest(String showtimeId, List<String> seatIds) {
        this(showtimeId, seatIds, null);
    }
}
