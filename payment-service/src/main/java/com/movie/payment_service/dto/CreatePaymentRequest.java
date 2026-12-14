package com.movie.payment_service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreatePaymentRequest(@NotBlank(message = "Thiếu mã đơn") @Size(max = 36) String bookingId) {
}
