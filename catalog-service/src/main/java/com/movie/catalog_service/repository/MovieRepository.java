package com.movie.catalog_service.repository;

import com.movie.catalog_service.entity.Movie;
import com.movie.catalog_service.entity.MovieStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MovieRepository extends JpaRepository<Movie, String> {

    /** Lọc theo trạng thái (null = tất cả) và từ khóa trong tên phim (null = bỏ qua) */
    @Query("""
            SELECT m FROM Movie m
            WHERE (:status IS NULL OR m.status = :status)
              AND (:keyword IS NULL OR LOWER(m.title) LIKE LOWER(CONCAT('%', :keyword, '%')))
            """)
    Page<Movie> search(@Param("status") MovieStatus status,
                       @Param("keyword") String keyword,
                       Pageable pageable);
}
