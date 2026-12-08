package com.movie.payment_service.entity;

public enum IncidentType {
    DLQ_MESSAGE("Tin nhắn xử lý lỗi"),
    CHARGED_NO_SEAT("Đã trừ tiền nhưng không giữ được ghế"),
    REFUND_FAILED("Hoàn tiền thất bại"),
    STUCK_ORDER("Đơn kẹt quá lâu"),
    AMOUNT_MISMATCH("Sai số tiền");

    private final String label;

    IncidentType(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
