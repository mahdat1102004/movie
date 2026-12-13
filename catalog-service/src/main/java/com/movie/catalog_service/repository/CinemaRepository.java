package com.movie.catalog_service.repository;

import com.movie.catalog_service.entity.Cinema;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CinemaRepository extends JpaRepository<Cinema, String> {

    List<Cinema> findByActiveTrueOrderByCityAscNameAsc();

    List<Cinema> findByActiveTrueAndCityIgnoreCaseOrderByNameAsc(String city);
}
