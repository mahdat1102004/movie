package com.movie.catalog_service.repository;

import com.movie.catalog_service.entity.Room;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RoomRepository extends JpaRepository<Room, String> {

    List<Room> findByCinemaIdOrderByNameAsc(String cinemaId);

    boolean existsByCinemaIdAndNameIgnoreCase(String cinemaId, String name);
}
