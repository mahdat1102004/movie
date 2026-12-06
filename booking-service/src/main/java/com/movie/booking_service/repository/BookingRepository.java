package com.movie.booking_service.repository;

import com.movie.booking_service.entity.Booking;
import com.movie.booking_service.entity.BookingStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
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

    List<Booking> findByCreatedAtGreaterThanEqualAndCreatedAtLessThan(LocalDateTime from, LocalDateTime to);

    @Query("""
            select distinct b from Booking b left join fetch b.seats
            where b.status = :status and b.startTime >= :from and b.startTime < :to
            """)
    List<Booking> findWithSeatsByStatusAndStartTimeBetween(@Param("status") BookingStatus status,
                                                          @Param("from") LocalDateTime from,
                                                          @Param("to") LocalDateTime to);

    @Query(value = """
            select b from Booking b
            where (:status is null or b.status = :status)
              and (:keyword is null
                   or lower(b.movieTitle) like lower(concat('%', :keyword, '%'))
                   or lower(b.userName) like lower(concat('%', :keyword, '%'))
                   or lower(b.cinemaName) like lower(concat('%', :keyword, '%'))
                   or b.id like concat(:keyword, '%')
                   or b.userId = :keyword)
            """,
            countQuery = """
            select count(b) from Booking b
            where (:status is null or b.status = :status)
              and (:keyword is null
                   or lower(b.movieTitle) like lower(concat('%', :keyword, '%'))
                   or lower(b.userName) like lower(concat('%', :keyword, '%'))
                   or lower(b.cinemaName) like lower(concat('%', :keyword, '%'))
                   or b.id like concat(:keyword, '%')
                   or b.userId = :keyword)
            """)
    Page<Booking> adminSearch(@Param("status") BookingStatus status,
                              @Param("keyword") String keyword,
                              Pageable pageable);
}
