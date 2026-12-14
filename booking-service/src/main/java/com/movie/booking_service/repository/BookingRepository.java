package com.movie.booking_service.repository;

import com.movie.booking_service.entity.Booking;
import com.movie.booking_service.entity.BookingSeat;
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

    List<Booking> findByStatusInAndExpiresAtBefore(Collection<BookingStatus> statuses, LocalDateTime time);

    @Query("select b.id from Booking b where b.showtimeId = :showtimeId and b.status = :status")
    List<String> findIdsByShowtimeAndStatus(@Param("showtimeId") String showtimeId,
                                            @Param("status") BookingStatus status);

    @Query("select s from BookingSeat s join fetch s.booking where s.activeKey in :keys")
    List<BookingSeat> findActiveSeats(@Param("keys") Collection<String> keys);

    @Query("""
            select s.seatId from BookingSeat s
            where s.booking.showtimeId = :showtimeId and s.booking.status = :status
            """)
    List<String> findSeatIdsByShowtimeAndStatus(@Param("showtimeId") String showtimeId,
                                                @Param("status") BookingStatus status);

    @Query("""
            select b.showtimeId, b.movieId, b.movieTitle, b.cinemaName, b.startTime,
                   count(distinct b.id), count(s.id), coalesce(sum(s.price), 0)
            from Booking b join b.seats s
            where b.status = :status and b.startTime >= :from and b.startTime < :to
            group by b.showtimeId, b.movieId, b.movieTitle, b.cinemaName, b.startTime
            """)
    List<Object[]> sumByShowtime(@Param("status") BookingStatus status,
                                 @Param("from") LocalDateTime from,
                                 @Param("to") LocalDateTime to);

    @Query("""
            select s.ticketType, s.seatType, count(s.id), coalesce(sum(s.price), 0)
            from BookingSeat s join s.booking b
            where b.status = :status and b.startTime >= :from and b.startTime < :to
            group by s.ticketType, s.seatType
            """)
    List<Object[]> sumByTicketType(@Param("status") BookingStatus status,
                                   @Param("from") LocalDateTime from,
                                   @Param("to") LocalDateTime to);

    @Query("""
            select count(b.id) from Booking b
            where b.status = :status and b.startTime >= :from and b.startTime < :to
            group by b.userId
            """)
    List<Long> countPerUser(@Param("status") BookingStatus status,
                            @Param("from") LocalDateTime from,
                            @Param("to") LocalDateTime to);

    @Query("""
            select year(b.startTime), month(b.startTime), b.movieId, b.movieTitle, b.cinemaName,
                   count(distinct b.id), count(s.id), coalesce(sum(s.price), 0)
            from Booking b join b.seats s
            where b.status = :status and b.startTime >= :from and b.startTime < :to
            group by year(b.startTime), month(b.startTime), b.movieId, b.movieTitle, b.cinemaName
            """)
    List<Object[]> sumByMonthMovieCinema(@Param("status") BookingStatus status,
                                         @Param("from") LocalDateTime from,
                                         @Param("to") LocalDateTime to);

    @Query("""
            select distinct b from Booking b left join fetch b.seats
            where b.createdAt >= :from and b.createdAt < :to
            """)
    List<Booking> findWithSeatsByCreatedAtBetween(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("""
            select coalesce(sum(b.totalPrice), 0) from Booking b
            where b.status = :status and b.createdAt >= :from and b.createdAt < :to
            """)
    long sumTotalPriceByStatusAndCreatedAtBetween(@Param("status") BookingStatus status,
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
