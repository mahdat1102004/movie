package com.movie.catalog_service.service;

import com.movie.catalog_service.dto.response.AdminOverviewResponse;
import com.movie.catalog_service.dto.response.CinemaResponse;
import com.movie.catalog_service.dto.response.MonthlyCapacityResponse;
import com.movie.catalog_service.dto.response.RoomResponse;
import com.movie.catalog_service.dto.response.ShowtimeCapacityResponse;
import com.movie.catalog_service.dto.response.ShowtimeResponse;
import com.movie.catalog_service.entity.MovieStatus;
import com.movie.catalog_service.entity.Room;
import com.movie.catalog_service.entity.ShowtimeStatus;
import com.movie.catalog_service.exception.BadRequestException;
import com.movie.catalog_service.repository.CinemaRepository;
import com.movie.catalog_service.repository.MovieRepository;
import com.movie.catalog_service.repository.RoomRepository;
import com.movie.catalog_service.repository.SeatRepository;
import com.movie.catalog_service.repository.ShowtimeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AdminCatalogService {
    private static final int MAX_RANGE_DAYS = 62;
    private static final int ANALYTICS_RANGE_DAYS = 400;

    private final MovieRepository movieRepository;
    private final CinemaRepository cinemaRepository;
    private final RoomRepository roomRepository;
    private final ShowtimeRepository showtimeRepository;
    private final SeatRepository seatRepository;
    private final Clock clock;

    @Transactional(readOnly = true)
    public AdminOverviewResponse overview() {
        var movies = movieRepository.findAll();
        long nowShowing = movies.stream().filter(m -> m.getStatus() == MovieStatus.NOW_SHOWING).count();
        long comingSoon = movies.stream().filter(m -> m.getStatus() == MovieStatus.COMING_SOON).count();
        long ended = movies.stream().filter(m -> m.getStatus() == MovieStatus.ENDED).count();
        long activeRooms = roomRepository.findAll().stream()
                .filter(r -> r.getActive() && r.getCinema().getActive()).count();
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDateTime endOfDay = now.toLocalDate().plusDays(1).atStartOfDay();
        return new AdminOverviewResponse(movies.size(), nowShowing, comingSoon, ended,
                cinemaRepository.findByActiveTrueOrderByCityAscNameAsc().size(), activeRooms,
                showtimeRepository.countByStatusAndStartTimeAfter(ShowtimeStatus.SCHEDULED, now),
                showtimeRepository.countByStatusAndStartTimeBetween(ShowtimeStatus.SCHEDULED, now, endOfDay));
    }

    @Transactional(readOnly = true)
    public List<ShowtimeResponse> showtimes(LocalDate from, LocalDate to, String movieId, String cinemaId,
                                           ShowtimeStatus status) {
        LocalDate start = from != null ? from : LocalDate.now(clock);
        LocalDate end = to != null ? to : start.plusDays(6);
        if (end.isBefore(start)) throw new BadRequestException("Ngày kết thúc phải sau ngày bắt đầu");
        if (start.plusDays(MAX_RANGE_DAYS).isBefore(end)) {
            throw new BadRequestException("Chỉ xem tối đa " + MAX_RANGE_DAYS + " ngày một lần");
        }
        return showtimeRepository.adminSearch(start.atStartOfDay(), end.plusDays(1).atStartOfDay(),
                        StringUtils.hasText(movieId) ? movieId : null,
                        StringUtils.hasText(cinemaId) ? cinemaId : null, status)
                .stream().map(ShowtimeResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<ShowtimeCapacityResponse> capacity(LocalDate from, LocalDate to) {
        LocalDate end = to != null ? to : LocalDate.now(clock);
        LocalDate start = from != null ? from : end.minusDays(89);
        if (end.isBefore(start)) throw new BadRequestException("Ngày kết thúc phải sau ngày bắt đầu");
        if (start.plusDays(ANALYTICS_RANGE_DAYS).isBefore(end)) {
            throw new BadRequestException("Chỉ phân tích tối đa " + ANALYTICS_RANGE_DAYS + " ngày một lần");
        }
        Map<String, Long> seatsByRoom = seatRepository.countByRoom().stream()
                .collect(Collectors.toMap(r -> (String) r[0], r -> (Long) r[1]));
        return showtimeRepository.adminSearch(start.atStartOfDay(), end.plusDays(1).atStartOfDay(),
                        null, null, ShowtimeStatus.SCHEDULED)
                .stream()
                .map(s -> new ShowtimeCapacityResponse(s.getId(), s.getMovie().getId(), s.getMovie().getTitle(),
                        s.getRoom().getCinema().getId(), s.getRoom().getCinema().getName(), s.getRoom().getName(),
                        s.getStartTime(), s.getBasePrice(), seatsByRoom.getOrDefault(s.getRoom().getId(), 0L)))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<MonthlyCapacityResponse> monthlyCapacity(LocalDate from, LocalDate to) {
        LocalDate end = to != null ? to : LocalDate.now(clock);
        LocalDate start = from != null ? from : end.minusDays(179);
        if (end.isBefore(start)) throw new BadRequestException("Ngày kết thúc phải sau ngày bắt đầu");
        if (start.plusDays(ANALYTICS_RANGE_DAYS).isBefore(end)) {
            throw new BadRequestException("Chỉ phân tích tối đa " + ANALYTICS_RANGE_DAYS + " ngày một lần");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        Map<String, Long> seatsByRoom = seatRepository.countByRoom().stream()
                .collect(Collectors.toMap(r -> (String) r[0], r -> (Long) r[1]));
        return showtimeRepository.adminSearch(start.atStartOfDay(), end.plusDays(1).atStartOfDay(),
                        null, null, ShowtimeStatus.SCHEDULED)
                .stream()
                .filter(s -> !s.getStartTime().isAfter(now))
                .collect(Collectors.groupingBy(s -> List.of(YearMonth.from(s.getStartTime()).toString(),
                        s.getMovie().getId(), s.getRoom().getCinema().getId())))
                .values().stream()
                .map(list -> {
                    var first = list.get(0);
                    return new MonthlyCapacityResponse(YearMonth.from(first.getStartTime()).toString(),
                            first.getMovie().getId(), first.getMovie().getTitle(), first.getMovie().getPosterUrl(),
                            first.getRoom().getCinema().getId(), first.getRoom().getCinema().getName(),
                            list.size(),
                            list.stream().mapToLong(s -> seatsByRoom.getOrDefault(s.getRoom().getId(), 0L)).sum());
                })
                .sorted(Comparator.comparing(MonthlyCapacityResponse::month)
                        .thenComparing(MonthlyCapacityResponse::movieTitle)
                        .thenComparing(MonthlyCapacityResponse::cinemaName))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<RoomResponse> rooms() {
        return roomRepository.findAll().stream()
                .sorted(Comparator.comparing((Room r) -> r.getCinema().getName()).thenComparing(Room::getName))
                .map(RoomResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<CinemaResponse> cinemas() {
        return cinemaRepository.findAll(Sort.by("city", "name")).stream().map(CinemaResponse::from).toList();
    }
}
