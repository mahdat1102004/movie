package com.movie.booking_service.entity;

public enum BookingStatus {
    PENDING,
    PAYING,
    PAID,
    CANCELLED,
    EXPIRED;

    public boolean holdsSeats() {
        return this == PENDING || this == PAYING;
    }
}
