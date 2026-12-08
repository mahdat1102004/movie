package com.movie.booking_service.dto;

import jakarta.validation.constraints.NotBlank;

public record InternalPaymentStartRequest(@NotBlank String userId, @NotBlank String txnRef) {
}
