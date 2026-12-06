package com.movie.booking_service.dto;

import jakarta.validation.constraints.Size;

public record ConfirmPaymentRequest(@Size(max = 64) String paymentRef) {
}
