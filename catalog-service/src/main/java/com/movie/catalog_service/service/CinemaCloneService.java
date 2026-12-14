package com.movie.catalog_service.service;

import com.movie.catalog_service.dto.request.CloneCinemaRequest;
import com.movie.catalog_service.dto.response.CloneCinemaResponse;
import com.movie.catalog_service.entity.*;
import com.movie.catalog_service.exception.BadRequestException;
import com.movie.catalog_service.repository.RoomRepository;
import com.movie.catalog_service.repository.ShowtimeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class CinemaCloneService {
    private static final int DEFAULT_DAYS = 7;

    private final CinemaService cinemaService;
    private final RoomRepository roomRepository;
    private final ShowtimeRepository showtimeRepository;
    private final Clock clock;

    @Transactional
    public CloneCinemaResponse cloneInto(String targetId, CloneCinemaRequest req) {
        if (targetId.equals(req.sourceCinemaId())) {
            throw new BadRequestException("Không thể nhân bản rạp từ chính nó");
        }
        Cinema target = cinemaService.find(targetId);
        Cinema source = cinemaService.find(req.sourceCinemaId());
        if (!target.getActive()) {
            throw new BadRequestException("Rạp đã ngừng hoạt động");
        }

        Map<String, Room> existing = new HashMap<>();
        roomRepository.findByCinemaIdOrderByNameAsc(target.getId())
                .forEach(r -> existing.put(r.getName().trim().toLowerCase(), r));

        Map<String, Room> roomMap = new HashMap<>();
        int created = 0;
        int reused = 0;
        int seats = 0;
        for (Room src : roomRepository.findByCinemaIdOrderByNameAsc(source.getId())) {
            if (!src.getActive()) continue;
            Room same = existing.get(src.getName().trim().toLowerCase());
            if (same != null) {
                roomMap.put(src.getId(), same);
                reused++;
                continue;
            }
            Room copy = Room.builder()
                    .cinema(target).name(src.getName())
                    .rowCount(src.getRowCount()).columnCount(src.getColumnCount())
                    .build();
            src.getSeats().forEach(s -> copy.getSeats().add(Seat.builder()
                    .room(copy).rowName(s.getRowName()).seatLabel(s.getSeatLabel())
                    .seatType(s.getSeatType()).gridRow(s.getGridRow()).gridColumn(s.getGridColumn())
                    .build()));
            roomMap.put(src.getId(), roomRepository.save(copy));
            created++;
            seats += copy.getSeats().size();
        }

        int showCreated = 0;
        int showSkipped = 0;
        if (Boolean.TRUE.equals(req.copyShowtimes())) {
            LocalDateTime now = LocalDateTime.now(clock);
            int days = req.days() == null ? DEFAULT_DAYS : req.days();
            List<Showtime> plan = showtimeRepository.findByCinemaBetween(source.getId(), ShowtimeStatus.SCHEDULED,
                    now, now.toLocalDate().plusDays(days).atStartOfDay());
            for (Showtime s : plan) {
                Room room = roomMap.get(s.getRoom().getId());
                LocalDateTime end = ShowtimeService.endTimeOf(s.getStartTime(), s.getMovie().getDuration());
                if (room == null || s.getMovie().getStatus() == MovieStatus.ENDED
                        || showtimeRepository.existsOverlap(room.getId(), s.getStartTime(), end, null)) {
                    showSkipped++;
                    continue;
                }
                showtimeRepository.save(Showtime.builder()
                        .movie(s.getMovie()).room(room)
                        .startTime(s.getStartTime()).endTime(end)
                        .basePrice(s.getBasePrice()).format(s.getFormat() == null ? "2D" : s.getFormat())
                        .status(ShowtimeStatus.SCHEDULED)
                        .build());
                showCreated++;
            }
        }
        return new CloneCinemaResponse(target.getId(), created, reused, seats, showCreated, showSkipped);
    }
}
