package com.movie.payment_service.dto;

public record ReturnResponse(boolean valid, String bookingId, String txnRef, String status, String message) {
    public static ReturnResponse from(VnpayResult r) {
        boolean valid = !"97".equals(r.rspCode()) && !"01".equals(r.rspCode()) && !"04".equals(r.rspCode());
        return new ReturnResponse(valid, r.bookingId(), r.txnRef(), r.status(), r.detail());
    }
}
