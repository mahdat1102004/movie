package com.movie.booking_service.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.BatchSize;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "bookings", indexes = {
        @Index(name = "idx_booking_user", columnList = "user_id"),
        @Index(name = "idx_booking_showtime", columnList = "showtime_id"),
        @Index(name = "idx_booking_status_expires", columnList = "status, expires_at")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Booking {
    @Id
    @Column(length = 36)
    private String id;

    @Column(name = "user_id", nullable = false, length = 36)
    private String userId;

    @Column(name = "user_name", length = 100)
    private String userName;

    @Column(name = "showtime_id", nullable = false, length = 36)
    private String showtimeId;

    @Column(name = "movie_id", length = 36)
    private String movieId;

    @Column(name = "movie_title")
    private String movieTitle;

    @Column(name = "movie_poster_url", length = 1000)
    private String moviePosterUrl;

    @Column(name = "cinema_name")
    private String cinemaName;

    @Column(name = "room_name")
    private String roomName;

    @Column(name = "start_time")
    private LocalDateTime startTime;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private BookingStatus status;

    @Column(name = "total_price", nullable = false)
    private Long totalPrice;

    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "cancel_reason")
    private String cancelReason;

    @Column(name = "paid_at")
    private LocalDateTime paidAt;

    @Column(name = "payment_ref", length = 64)
    private String paymentRef;

    @Column(name = "payment_txn_ref", length = 40)
    private String paymentTxnRef;

    @Column(name = "confirm_source", length = 20)
    private String confirmSource;

    @Column(name = "refund_status", length = 20)
    private String refundStatus;

    @Column(name = "refund_reason")
    private String refundReason;

    @Column(name = "refunded_at")
    private LocalDateTime refundedAt;

    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;

    @Version
    @Column(nullable = false, columnDefinition = "bigint default 0")
    @Builder.Default
    private long version = 0;

    @BatchSize(size = 200)
    @OneToMany(mappedBy = "booking", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @OrderBy("seatLabel ASC")
    @Builder.Default
    private List<BookingSeat> seats = new ArrayList<>();

    @PrePersist
    void prePersist() {
        if (id == null) id = UUID.randomUUID().toString();
    }

    public List<String> seatIds() {
        return seats.stream().map(BookingSeat::getSeatId).toList();
    }
}
