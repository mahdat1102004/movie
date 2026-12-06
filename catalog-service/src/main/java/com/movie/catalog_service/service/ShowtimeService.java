package com.movie.catalog_service.service;

import com.movie.catalog_service.dto.request.ShowtimeRequest;
import com.movie.catalog_service.dto.response.ShowtimeResponse;
import com.movie.catalog_service.entity.Movie;
import com.movie.catalog_service.entity.MovieStatus;
import com.movie.catalog_service.entity.Room;
import com.movie.catalog_service.entity.Showtime;
import com.movie.catalog_service.entity.ShowtimeStatus;
import com.movie.catalog_service.exception.BadRequestException;
import com.movie.catalog_service.exception.ResourceNotFoundException;
import com.movie.catalog_service.repository.MovieRepository;
import com.movie.catalog_service.repository.RoomRepository;
import com.movie.catalog_service.repository.ShowtimeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ShowtimeService {

    /** Thời gian dọn phòng giữa 2 suất (phút) */
    public static final int CLEANING_MINUTES = 15;
    /** Lịch chiếu cho khách xem trước tối đa bao nhiêu ngày */
    public static final int BOOKING_WINDOW_DAYS = 14;

    private final ShowtimeRepository showtimeRepository;
    private final MovieRepository movieRepository;
    private final RoomRepository roomRepository;
    private final Clock clock;

    /** Suất chiếu của phim trong 1 ngày; nếu là hôm nay thì bỏ các suất đã bắt đầu */
    @Transactional(readOnly = true)
    public List<ShowtimeResponse> byMovieAndDate(String movieId, LocalDate date, String city) {
        if (!movieRepository.existsById(movieId)) {
            throw new ResourceNotFoundException("phim", movieId);
        }
        var range = dayRange(date);
        return showtimeRepository.findByMovieBetween(movieId, ShowtimeStatus.SCHEDULED, range[0], range[1])
                .stream()
                .filter(s -> s.getRoom().getCinema().getActive())
                .filter(s -> !StringUtils.hasText(city) || s.getRoom().getCinema().getCity().equalsIgnoreCase(city))
                .map(ShowtimeResponse::from)
                .toList();
    }

    /** Các ngày (từ hôm nay) phim có suất chiếu — để hiện các nút chọn ngày */
    @Transactional(readOnly = true)
    public List<LocalDate> availableDates(String movieId) {
        LocalDateTime now = LocalDateTime.now(clock);
        return showtimeRepository.findByMovieBetween(movieId, ShowtimeStatus.SCHEDULED,
                        now, now.toLocalDate().plusDays(BOOKING_WINDOW_DAYS).atStartOfDay())
                .stream()
                .map(s -> s.getStartTime().toLocalDate())
                .distinct().sorted().toList();
    }

    @Transactional(readOnly = true)
    public List<ShowtimeResponse> byCinemaAndDate(String cinemaId, LocalDate date) {
        var range = dayRange(date);
        return showtimeRepository.findByCinemaBetween(cinemaId, ShowtimeStatus.SCHEDULED, range[0], range[1])
                .stream().map(ShowtimeResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public ShowtimeResponse getById(String id) {
        return ShowtimeResponse.from(find(id));
    }

    @Transactional
    public ShowtimeResponse create(ShowtimeRequest req) {
        Movie movie = movieRepository.findById(req.movieId())
                .orElseThrow(() -> new ResourceNotFoundException("phim", req.movieId()));
        Room room = roomRepository.findById(req.roomId())
                .orElseThrow(() -> new ResourceNotFoundException("phòng", req.roomId()));

        if (movie.getStatus() == MovieStatus.ENDED) {
            throw new BadRequestException("Phim đã ngừng chiếu, không thể tạo suất chiếu");
        }
        if (!room.getActive() || !room.getCinema().getActive()) {
            throw new BadRequestException("Phòng hoặc rạp đã ngừng hoạt động");
        }
        if (!req.startTime().isAfter(LocalDateTime.now(clock))) {
            throw new BadRequestException("Giờ chiếu phải ở tương lai");
        }

        LocalDateTime end = endTimeOf(req.startTime(), movie.getDuration());
        if (showtimeRepository.existsOverlap(room.getId(), req.startTime(), end, null)) {
            throw new BadRequestException(room.getName() + " đã có suất chiếu trùng khung giờ "
                    + req.startTime().toLocalTime() + " - " + end.toLocalTime());
        }

        Showtime s = Showtime.builder()
                .movie(movie).room(room)
                .startTime(req.startTime()).endTime(end)
                .basePrice(req.basePrice())
                .status(ShowtimeStatus.SCHEDULED)
                .build();
        return ShowtimeResponse.from(showtimeRepository.save(s));
    }

    @Transactional
    public ShowtimeResponse cancel(String id) {
        Showtime s = find(id);
        if (s.getStartTime().isBefore(LocalDateTime.now(clock))) {
            throw new BadRequestException("Suất chiếu đã bắt đầu, không thể hủy");
        }
        s.setStatus(ShowtimeStatus.CANCELLED);
        return ShowtimeResponse.from(s);
    }

    public static LocalDateTime endTimeOf(LocalDateTime start, int durationMinutes) {
        return start.plusMinutes(durationMinutes + CLEANING_MINUTES);
    }

    private Showtime find(String id) {
        return showtimeRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("suất chiếu", id));
    }

    private LocalDateTime[] dayRange(LocalDate date) {
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDate day = date != null ? date : now.toLocalDate();
        LocalDateTime from = day.atStartOfDay();
        if (day.equals(now.toLocalDate())) from = now;          // hôm nay: chỉ suất chưa chiếu
        return new LocalDateTime[]{from, day.plusDays(1).atStartOfDay()};
    }
}
