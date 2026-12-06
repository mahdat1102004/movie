package com.movie.booking_service.entity;

import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

@Entity
@Table(name = "booking_seats",
        indexes = @Index(name = "idx_booking_seat_seat", columnList = "seat_id"),
        uniqueConstraints = @UniqueConstraint(name = "uk_booking_seat_active", columnNames = "active_key"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BookingSeat {
    @Id
    @Column(length = 36)
    private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "booking_id", nullable = false)
    private Booking booking;

    @Column(name = "seat_id", nullable = false, length = 36)
    private String seatId;

    @Column(name = "seat_label", nullable = false, length = 10)
    private String seatLabel;

    @Column(name = "seat_type", nullable = false, length = 20)
    private String seatType;

    @Enumerated(EnumType.STRING)
    @Column(name = "ticket_type", length = 20)
    private TicketType ticketType;

    @Column(nullable = false)
    private Long price;

    @Column(name = "active_key", length = 80)
    private String activeKey;

    public static String activeKey(String showtimeId, String seatId) {
        return showtimeId + ":" + seatId;
    }

    @PrePersist
    void prePersist() {
        if (id == null) id = UUID.randomUUID().toString();
    }

    public TicketType effectiveTicketType() {
        return ticketType != null ? ticketType : TicketType.defaultFor(seatType);
    }
}
