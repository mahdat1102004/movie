package com.movie.payment_service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record IncidentActionRequest(
        @NotBlank @Pattern(regexp = "RETRY|CONFIRM_MANUAL|REFUND|CLOSE|NOTE", message = "Hành động không hợp lệ") String action,
        @Size(max = 1000, message = "Ghi chú tối đa 1000 ký tự") String note
) {
}
