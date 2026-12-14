package com.movie.payment_service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record MockPayRequest(
        @NotBlank @Size(max = 4000) String query,
        @NotBlank @Pattern(regexp = "SUCCESS|SUCCESS_NO_CALLBACK|DECLINED|CANCELLED") String outcome
) {
}
