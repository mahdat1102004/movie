package com.movie.catalog_service.repository;

import com.movie.catalog_service.entity.Showtime;
import com.movie.catalog_service.entity.ShowtimeStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface ShowtimeRepository extends JpaRepository<Showtime, String> {

    /** Suất chiếu của 1 phim trong khoảng thời gian, kèm phòng + rạp (tránh N+1) */
    @Query("""
            SELECT s FROM Showtime s
            JOIN FETCH s.room r JOIN FETCH r.cinema c JOIN FETCH s.movie m
            WHERE m.id = :movieId AND s.status = :status
              AND s.startTime >= :from AND s.startTime < :to
            ORDER BY c.name ASC, s.startTime ASC
            """)
    List<Showtime> findByMovieBetween(@Param("movieId") String movieId,
                                      @Param("status") ShowtimeStatus status,
                                      @Param("from") LocalDateTime from,
                                      @Param("to") LocalDateTime to);

    @Query("""
            SELECT s FROM Showtime s
            JOIN FETCH s.room r JOIN FETCH r.cinema c JOIN FETCH s.movie m
            WHERE c.id = :cinemaId AND s.status = :status
              AND s.startTime >= :from AND s.startTime < :to
            ORDER BY m.title ASC, s.startTime ASC
            """)
    List<Showtime> findByCinemaBetween(@Param("cinemaId") String cinemaId,
                                       @Param("status") ShowtimeStatus status,
                                       @Param("from") LocalDateTime from,
                                       @Param("to") LocalDateTime to);

    /** Các suất (chưa hủy) trong cùng phòng có khoảng thời gian giao với [start, end) */
    @Query("""
            SELECT COUNT(s) > 0 FROM Showtime s
            WHERE s.room.id = :roomId AND s.status = com.movie.catalog_service.entity.ShowtimeStatus.SCHEDULED
              AND s.startTime < :end AND s.endTime > :start
              AND (:excludeId IS NULL OR s.id <> :excludeId)
            """)
    boolean existsOverlap(@Param("roomId") String roomId,
                          @Param("start") LocalDateTime start,
                          @Param("end") LocalDateTime end,
                          @Param("excludeId") String excludeId);

    boolean existsByMovieId(String movieId);

    boolean existsByRoomId(String roomId);

    boolean existsByStartTimeAfter(LocalDateTime time);
}
