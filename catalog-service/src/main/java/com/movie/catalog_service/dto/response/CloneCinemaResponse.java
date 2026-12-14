package com.movie.catalog_service.dto.response;

public record CloneCinemaResponse(String cinemaId, int roomsCreated, int roomsReused, int seatsCreated,
                                  int showtimesCreated, int showtimesSkipped) {
}
