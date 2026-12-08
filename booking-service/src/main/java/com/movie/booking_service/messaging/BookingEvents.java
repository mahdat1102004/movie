package com.movie.booking_service.messaging;

import com.movie.booking_service.dto.BookingResponse;
import com.movie.booking_service.entity.Booking;

import java.time.OffsetDateTime;
import java.util.UUID;

public final class BookingEvents {

    private BookingEvents() {
    }

    public static BookingEvent of(String type, Booking b, String kind, String reason) {
        return new BookingEvent(
                UUID.randomUUID().toString(),
                type,
                b.getId(),
                b.getUserId(),
                b.getUserName(),
                b.getPaymentTxnRef(),
                b.getPaymentRef(),
                BookingResponse.ticketCode(b),
                b.getMovieTitle(),
                b.getCinemaName(),
                b.getRoomName(),
                b.getStartTime() == null ? null : b.getStartTime().toString(),
                b.getSeats().stream().map(s -> s.getSeatLabel() + " (" + s.effectiveTicketType().label() + ")").toList(),
                b.getTotalPrice(),
                kind,
                reason,
                OffsetDateTime.now().toString());
    }

    public static BookingEvent withTxn(BookingEvent e, String txnRef) {
        return new BookingEvent(e.eventId(), e.type(), e.bookingId(), e.userId(), e.userName(), txnRef, e.paymentRef(),
                e.ticketCode(), e.movieTitle(), e.cinemaName(), e.roomName(), e.startTime(), e.seats(), e.totalPrice(),
                e.kind(), e.reason(), e.occurredAt());
    }
}
