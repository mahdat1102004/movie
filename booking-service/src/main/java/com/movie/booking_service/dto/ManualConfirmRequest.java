package com.movie.booking_service.dto;

import jakarta.validation.constraints.NotBlank;

public record ManualConfirmRequest(String txnRef, @NotBlank String actor) {
}
