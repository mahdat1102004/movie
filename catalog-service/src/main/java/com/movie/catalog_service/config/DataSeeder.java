package com.movie.catalog_service.config;

import com.movie.catalog_service.entity.*;
import com.movie.catalog_service.repository.CinemaRepository;
import com.movie.catalog_service.repository.MovieRepository;
import com.movie.catalog_service.repository.RoomRepository;
import com.movie.catalog_service.repository.ShowtimeRepository;
import com.movie.catalog_service.service.RoomService;
import com.movie.catalog_service.service.ShowtimeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.seed-data", havingValue = "true", matchIfMissing = true)
public class DataSeeder implements ApplicationRunner {
    private static final LocalTime[] SLOTS = {
            LocalTime.of(9, 0), LocalTime.of(12, 0), LocalTime.of(15, 0), LocalTime.of(18, 0), LocalTime.of(21, 0)
    };

    private final MovieRepository movieRepository;
    private final CinemaRepository cinemaRepository;
    private final RoomRepository roomRepository;
    private final ShowtimeRepository showtimeRepository;
    private final Clock clock;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (movieRepository.count() == 0) {
            seedMovies();
        }
        if (cinemaRepository.count() == 0) {
            seedCinemasAndRooms();
        } else {
            addCoupleRows();
        }
        if (!showtimeRepository.existsByStartTimeAfter(LocalDateTime.now(clock))) {
            seedShowtimes(7);
        }
        fillMissingFormats();
        fillMissingPosters();
    }

    private void seedMovies() {
        LocalDate today = LocalDate.now(clock);
        movieRepository.saveAll(List.of(
                movie("Hành Tinh Cuối Cùng", "Khoa học viễn tưởng, Phiêu lưu", 148, today.minusDays(20), "Mỹ", "Phụ đề", "T13",
                        "Đoàn phi hành gia cuối cùng của Trái Đất lên đường tìm một hành tinh có thể sống được, "
                                + "trong khi thời gian ở quê nhà trôi nhanh hơn họ tưởng.", MovieStatus.NOW_SHOWING),
                movie("Bóng Ma Phố Cổ", "Kinh dị", 105, today.minusDays(12), "Việt Nam", "Tiếng Việt", "T18",
                        "Một nhóm bạn trẻ thuê căn nhà cổ giữa phố Hà Nội để làm video, rồi phát hiện căn nhà có người ở từ trước.",
                        MovieStatus.NOW_SHOWING),
                movie("Mèo Mun Phiêu Lưu Ký", "Hoạt hình, Gia đình", 95, today.minusDays(8), "Nhật Bản", "Lồng tiếng", "P",
                        "Chú mèo đen Mun lạc khỏi nhà và băng qua cả thành phố để tìm về với cô chủ nhỏ.",
                        MovieStatus.NOW_SHOWING),
                movie("Cuộc Đua Tốc Độ", "Hành động", 132, today.minusDays(5), "Mỹ", "Phụ đề", "T16",
                        "Tay đua đường phố về hưu buộc phải trở lại đường đua để cứu em trai khỏi một băng nhóm nguy hiểm.",
                        MovieStatus.NOW_SHOWING),
                movie("Mùa Hè Năm Ấy", "Tình cảm, Hài", 118, today.minusDays(3), "Việt Nam", "Tiếng Việt", "T13",
                        "Kỳ nghỉ hè ở Đà Lạt làm thay đổi tình bạn của bốn người bạn thân vừa tốt nghiệp đại học.",
                        MovieStatus.NOW_SHOWING),
                movie("Thám Tử Sương Mù", "Trinh thám, Bí ẩn", 126, today.minusDays(1), "Anh", "Phụ đề", "T16",
                        "Một thám tử già ở London nhận vụ án cuối cùng trước khi nghỉ hưu: vụ mất tích không để lại dấu vết.",
                        MovieStatus.NOW_SHOWING),
                movie("Rồng Lửa Thức Giấc", "Hoạt hình, Phiêu lưu", 110, today.plusDays(10), "Mỹ", "Lồng tiếng", "P",
                        "Cậu bé chăn cừu kết bạn với chú rồng con cuối cùng còn sót lại trên núi lửa.", MovieStatus.COMING_SOON),
                movie("Chiến Binh Thép 3", "Hành động, Khoa học viễn tưởng", 140, today.plusDays(18), "Mỹ", "Phụ đề", "T13",
                        "Phần tiếp theo của loạt phim robot chiến đấu bảo vệ thành phố khỏi trí tuệ nhân tạo nổi loạn.",
                        MovieStatus.COMING_SOON),
                movie("Gia Đình Là Số Một", "Hài, Gia đình", 100, today.plusDays(25), "Việt Nam", "Tiếng Việt", "K",
                        "Ba thế hệ trong một nhà cùng chuẩn bị đám cưới cho cô út, và mọi thứ đều đi sai kế hoạch.",
                        MovieStatus.COMING_SOON)
        ));
        log.info("Đã tạo dữ liệu mẫu: phim");
    }

    private Movie movie(String title, String genre, int duration, LocalDate release, String country, String language,
                        String age, String description, MovieStatus status) {
        return Movie.builder().title(title).genre(genre).duration(duration).releaseDate(release)
                .country(country).language(language).ageRating(age).description(description)
                .director("Đang cập nhật").actors("Đang cập nhật").posterUrl(posterOf(title)).status(status).build();
    }

    private void seedCinemasAndRooms() {
        Cinema c1 = cinemaRepository.save(Cinema.builder().name("CineTicket Quận 1")
                .address("12 Lê Lợi, Quận 1").city("Hồ Chí Minh").hotline("1900 0001").build());
        Cinema c2 = cinemaRepository.save(Cinema.builder().name("CineTicket Thủ Đức")
                .address("216 Võ Văn Ngân, Thủ Đức").city("Hồ Chí Minh").hotline("1900 0002").build());
        Cinema c3 = cinemaRepository.save(Cinema.builder().name("CineTicket Cầu Giấy")
                .address("88 Xuân Thủy, Cầu Giấy").city("Hà Nội").hotline("1900 0003").build());

        for (Cinema c : List.of(c1, c2, c3)) {
            room(c, "Phòng 1", 9, 12, 2, 1);
            room(c, "Phòng 2", 11, 14, 3, 1);
        }
        log.info("Đã tạo dữ liệu mẫu: rạp, phòng, ghế");
    }

    private void room(Cinema cinema, String name, int rows, int cols, int vipRows, int coupleRows) {
        Room room = Room.builder().cinema(cinema).name(name).rowCount(rows).columnCount(cols).build();
        room.getSeats().addAll(RoomService.generateSeats(room, vipRows, coupleRows));
        roomRepository.save(room);
    }

    private static final Map<String, String> POSTERS = Map.of(
            "Hành Tinh Cuối Cùng", "hanh-tinh-cuoi-cung",
            "Bóng Ma Phố Cổ", "bong-ma-pho-co",
            "Mèo Mun Phiêu Lưu Ký", "meo-mun-phieu-luu-ky",
            "Cuộc Đua Tốc Độ", "cuoc-dua-toc-do",
            "Mùa Hè Năm Ấy", "mua-he-nam-ay",
            "Thám Tử Sương Mù", "tham-tu-suong-mu",
            "Rồng Lửa Thức Giấc", "rong-lua-thuc-giac",
            "Chiến Binh Thép 3", "chien-binh-thep-3",
            "Gia Đình Là Số Một", "gia-dinh-la-so-mot");

    private static String posterOf(String title) {
        String slug = POSTERS.get(title);
        return slug == null ? null : "/posters/" + slug + ".jpg";
    }

    private void fillMissingPosters() {
        List<Movie> missing = movieRepository.findAll().stream()
                .filter(m -> m.getPosterUrl() == null && posterOf(m.getTitle()) != null).toList();
        missing.forEach(m -> m.setPosterUrl(posterOf(m.getTitle())));
        if (!missing.isEmpty()) log.info("Đã gán poster cho {} phim", missing.size());
    }

    private static String formatOf(Room room) {
        return room.getName().endsWith("2") ? "3D" : Showtime.DEFAULT_FORMAT;
    }

    private void fillMissingFormats() {
        List<Showtime> missing = showtimeRepository.findByFormatIsNull();
        missing.forEach(s -> s.setFormat(formatOf(s.getRoom())));
        if (!missing.isEmpty()) log.info("Đã gán định dạng 2D/3D cho {} suất chiếu", missing.size());
    }

    private void addCoupleRows() {
        int added = 0;
        for (Room room : roomRepository.findAll()) {
            boolean hasCouple = room.getSeats().stream().anyMatch(s -> s.getSeatType() == SeatType.COUPLE);
            if (hasCouple || room.getRowCount() >= 26) continue;
            room.setRowCount(room.getRowCount() + 1);
            room.getSeats().addAll(RoomService.coupleRow(room, room.getRowCount()));
            added++;
        }
        if (added > 0) log.info("Đã thêm hàng ghế đôi cho {} phòng", added);
    }

    private void seedShowtimes(int days) {
        List<Movie> nowShowing = movieRepository.findAll().stream()
                .filter(m -> m.getStatus() == MovieStatus.NOW_SHOWING).toList();
        List<Room> rooms = roomRepository.findAll().stream().filter(Room::getActive).toList();
        if (nowShowing.isEmpty() || rooms.isEmpty()) return;

        LocalDateTime now = LocalDateTime.now(clock);
        List<Showtime> list = new ArrayList<>();
        for (int d = 0; d < days; d++) {
            LocalDate day = now.toLocalDate().plusDays(d);
            boolean weekend = day.getDayOfWeek() == DayOfWeek.SATURDAY || day.getDayOfWeek() == DayOfWeek.SUNDAY;
            for (int r = 0; r < rooms.size(); r++) {
                for (int s = 0; s < SLOTS.length; s++) {
                    LocalDateTime start = day.atTime(SLOTS[s]);
                    if (!start.isAfter(now)) continue;
                    Movie m = nowShowing.get((r + s + d) % nowShowing.size());
                    long price = (SLOTS[s].getHour() >= 17 ? 95_000 : 75_000) + (weekend ? 10_000 : 0);
                    list.add(Showtime.builder().movie(m).room(rooms.get(r)).startTime(start)
                            .endTime(ShowtimeService.endTimeOf(start, m.getDuration()))
                            .basePrice(price).format(formatOf(rooms.get(r))).status(ShowtimeStatus.SCHEDULED).build());
                }
            }
        }
        showtimeRepository.saveAll(list);
        log.info("Đã tạo {} suất chiếu mẫu cho {} ngày tới", list.size(), days);
    }
}
