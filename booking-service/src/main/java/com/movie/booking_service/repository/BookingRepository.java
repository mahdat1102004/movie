package com.movie.booking_service.repository;

import com.movie.booking_service.entity.Booking;
import com.movie.booking_service.entity.BookingStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface BookingRepository extends JpaRepository<Booking, String> {

    List<Booking> findByUserIdOrderByCreatedAtDesc(String userId);

    List<Booking> findByUserIdAndShowtimeIdAndStatus(String userId, String showtimeId, BookingStatus status);

    List<Booking> findByStatusAndExpiresAtBefore(BookingStatus status, LocalDateTime time);

    @Query("""
            select s.seatId from BookingSeat s
            where s.booking.showtimeId = :showtimeId and s.booking.status = :status
            """)
    List<String> findSeatIdsByShowtimeAndStatus(@Param("showtimeId") String showtimeId,
                                                @Param("status") BookingStatus status);

    @Query("""
            select count(s) > 0 from BookingSeat s
            where s.booking.showtimeId = :showtimeId and s.booking.status = :status and s.seatId in :seatIds
            """)
    boolean anySeatInStatus(@Param("showtimeId") String showtimeId,
                            @Param("seatIds") Collection<String> seatIds,
                            @Param("status") BookingStatus status);
}
