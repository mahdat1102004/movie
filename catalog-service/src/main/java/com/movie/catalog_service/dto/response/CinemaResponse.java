package com.movie.catalog_service.dto.response;

import com.movie.catalog_service.entity.Cinema;

public record CinemaResponse(String id, String name, String address, String city, String hotline, Boolean active) {
    public static CinemaResponse from(Cinema c) {
        return new CinemaResponse(c.getId(), c.getName(), c.getAddress(), c.getCity(), c.getHotline(), c.getActive());
    }
}
