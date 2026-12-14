package com.movie.payment_service.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;

public record VnpayResult(
        @JsonProperty("RspCode") String rspCode,
        @JsonProperty("Message") String message,
        @JsonIgnore String bookingId,
        @JsonIgnore String txnRef,
        @JsonIgnore String status,
        @JsonIgnore String detail
) {
    public static VnpayResult of(String rspCode, String message, String bookingId, String txnRef, String status, String detail) {
        return new VnpayResult(rspCode, message, bookingId, txnRef, status, detail);
    }
}
