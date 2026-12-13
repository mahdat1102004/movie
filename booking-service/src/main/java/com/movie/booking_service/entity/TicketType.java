package com.movie.booking_service.entity;

public enum TicketType {
    ADULT("Người lớn", false),
    STUDENT("HSSV-U22-GV", false),
    SENIOR("Người cao tuổi", false),
    COUPLE("Người lớn - Đôi", true);

    private final String label;
    private final boolean couple;

    TicketType(String label, boolean couple) {
        this.label = label;
        this.couple = couple;
    }

    public String label() {
        return label;
    }

    public boolean couple() {
        return couple;
    }

    public static TicketType defaultFor(String seatType) {
        return "COUPLE".equalsIgnoreCase(seatType) ? COUPLE : ADULT;
    }
}
