package com.movie.catalog_service.repository;

import com.movie.catalog_service.entity.Seat;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SeatRepository extends JpaRepository<Seat, String> {

    List<Seat> findByRoomIdOrderByGridRowAscGridColumnAsc(String roomId);
}
