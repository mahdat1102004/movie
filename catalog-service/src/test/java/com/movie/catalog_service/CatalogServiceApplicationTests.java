package com.movie.catalog_service;

import com.movie.catalog_service.config.DataSeeder;
import com.movie.catalog_service.dto.request.CinemaRequest;
import com.movie.catalog_service.dto.request.CloneCinemaRequest;
import com.movie.catalog_service.dto.request.MovieRequest;
import com.movie.catalog_service.dto.request.RoomRequest;
import com.movie.catalog_service.dto.request.ShowtimeRequest;
import com.movie.catalog_service.dto.response.MovieResponse;
import com.movie.catalog_service.dto.response.RoomResponse;
import com.movie.catalog_service.entity.MovieStatus;
import com.movie.catalog_service.entity.SeatType;
import com.movie.catalog_service.entity.Showtime;
import com.movie.catalog_service.exception.BadRequestException;
import com.movie.catalog_service.repository.*;
import com.movie.catalog_service.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

import static com.movie.catalog_service.TestClockConfig.NOW;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestClockConfig.class)
class CatalogServiceApplicationTests {
    @Autowired MovieService movieService;
    @Autowired CinemaService cinemaService;
    @Autowired RoomService roomService;
    @Autowired ShowtimeService showtimeService;
    @Autowired ShowtimeRepository showtimeRepository;
    @Autowired SeatRepository seatRepository;
    @Autowired RoomRepository roomRepository;
    @Autowired CinemaRepository cinemaRepository;
    @Autowired MovieRepository movieRepository;
    @Autowired Clock clock;
    @Autowired MockMvc mockMvc;
    @Autowired CinemaCloneService cinemaCloneService;

    MovieResponse movie;
    RoomResponse room;

    @BeforeEach
    void setUp() {
        showtimeRepository.deleteAll();
        roomRepository.deleteAll();
        cinemaRepository.deleteAll();
        movieRepository.deleteAll();

        movie = movieService.create(new MovieRequest("Phim Test", "Hành động", 120, LocalDate.of(2026, 11, 1),
                "Việt Nam", "Tiếng Việt", "T13", null, null, "Mô tả", null, null, MovieStatus.NOW_SHOWING));
        var cinema = cinemaService.create(new CinemaRequest("Rạp Test", "1 Đường A", "Hà Nội", null));
        room = roomService.create(new RoomRequest(cinema.id(), "Phòng 1", 6, 8, 2, 1));
    }

    @Test
    void taoPhong_sinhDuGhe_vaHangCuoiLaVip() {
        var seatMap = roomService.getSeatMap(room.id());
        assertThat(seatMap.seats()).hasSize(44);
        assertThat(seatMap.seats().get(0).seatLabel()).isEqualTo("A1");
        assertThat(seatMap.seats()).filteredOn(s -> s.seatType() == SeatType.VIP)
                .hasSize(16)
                .allMatch(s -> s.rowName().equals("D") || s.rowName().equals("E"));
        assertThat(seatMap.seats()).filteredOn(s -> s.seatType() == SeatType.COUPLE)
                .hasSize(4)
                .allMatch(s -> s.rowName().equals("F") && s.gridColumn() % 2 == 1);
    }

    @Test
    void nhanBanRac_chepPhongGheVaLichChieu_khongTaoDon() {
        LocalDateTime start = NOW.plusDays(1).withHour(18);
        showtimeService.create(new ShowtimeRequest(movie.id(), room.id(), start, 90_000L, "3D"));
        showtimeService.create(new ShowtimeRequest(movie.id(), room.id(), start.plusDays(10), 90_000L, null));
        var target = cinemaService.create(new CinemaRequest("Rạp Mới", "2 Đường B", "Đà Nẵng", null));

        var result = cinemaCloneService.cloneInto(target.id(), new CloneCinemaRequest(room.cinemaId(), true, 7));

        assertThat(result.roomsCreated()).isEqualTo(1);
        assertThat(result.showtimesCreated()).isEqualTo(1);
        var copied = roomService.listByCinema(target.id());
        assertThat(copied).singleElement().satisfies(r -> assertThat(r.name()).isEqualTo("Phòng 1"));
        var before = roomService.getSeatMap(room.id()).seats();
        var after = roomService.getSeatMap(copied.get(0).id()).seats();
        assertThat(after).extracting(x -> x.seatLabel() + x.seatType() + x.gridRow() + ":" + x.gridColumn())
                .containsExactlyElementsOf(before.stream().map(x -> x.seatLabel() + x.seatType() + x.gridRow() + ":" + x.gridColumn()).toList());
        var shows = showtimeService.byCinemaAndDate(target.id(), start.toLocalDate());
        assertThat(shows.toString()).contains("3D");

        var again = cinemaCloneService.cloneInto(target.id(), new CloneCinemaRequest(room.cinemaId(), true, 7));
        assertThat(again.roomsCreated()).isZero();
        assertThat(again.roomsReused()).isEqualTo(1);
        assertThat(again.showtimesCreated()).isZero();
        assertThat(again.showtimesSkipped()).isEqualTo(1);
        assertThatThrownBy(() -> cinemaCloneService.cloneInto(target.id(), new CloneCinemaRequest(target.id(), false, 7)))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void taoSuatChieu_tinhGioKetThuc_vaChanTrungLich() {
        LocalDateTime start = NOW.plusDays(1).withHour(18);
        var st = showtimeService.create(new ShowtimeRequest(movie.id(), room.id(), start, 90_000L, null));
        assertThat(st.endTime()).isEqualTo(start.plusMinutes(135));
        assertThat(st.format()).isEqualTo("2D");

        assertThatThrownBy(() -> showtimeService.create(
                new ShowtimeRequest(movie.id(), room.id(), start.plusHours(2), 90_000L, null)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("trùng");

        showtimeService.create(new ShowtimeRequest(movie.id(), room.id(), start.plusMinutes(135), 90_000L, null));
        assertThat(showtimeRepository.count()).isEqualTo(2);
    }

    @Test
    void lichChieuHomNay_anSuatDaQua_vaHienNgayCoSuat() {
        var m = movieRepository.findById(movie.id()).orElseThrow();
        var r = roomRepository.findById(room.id()).orElseThrow();
        showtimeRepository.save(Showtime.builder().movie(m).room(r)
                .startTime(NOW.withHour(8)).endTime(NOW.withHour(10)).basePrice(75_000L).build());
        showtimeService.create(new ShowtimeRequest(movie.id(), room.id(), NOW.withHour(14), 75_000L, "3D"));
        showtimeService.create(new ShowtimeRequest(movie.id(), room.id(), NOW.plusDays(2).withHour(14), 75_000L, null));

        var today = showtimeService.byMovieAndDate(movie.id(), NOW.toLocalDate(), null);
        assertThat(today).hasSize(1);
        assertThat(today.get(0).startTime().getHour()).isEqualTo(14);
        assertThat(today.get(0).cinemaName()).isEqualTo("Rạp Test");

        assertThat(showtimeService.byMovieAndDate(movie.id(), NOW.toLocalDate(), "Hồ Chí Minh")).isEmpty();
        assertThat(showtimeService.availableDates(movie.id()))
                .containsExactly(NOW.toLocalDate(), NOW.toLocalDate().plusDays(2));
    }

    @Test
    void timPhim_theoTrangThaiVaTuKhoa() {
        movieService.create(new MovieRequest("Sắp Ra Mắt", null, 100, null, null, null, null,
                null, null, null, null, null, MovieStatus.COMING_SOON));
        assertThat(movieService.search(MovieStatus.NOW_SHOWING, null, 0, 12).content())
                .extracting(MovieResponse::title).containsExactly("Phim Test");
        assertThat(movieService.search(null, "ra mắt", 0, 12).totalElements()).isEqualTo(1);
        assertThat(movieService.search(null, null, 0, 12).totalElements()).isEqualTo(2);
    }

    @Test
    void xoaPhimDaCoSuat_biChan() {
        showtimeService.create(new ShowtimeRequest(movie.id(), room.id(), NOW.plusDays(1), 75_000L, null));
        assertThatThrownBy(() -> movieService.delete(movie.id())).isInstanceOf(BadRequestException.class);
    }

    @Test
    void api_getCongKhai_ghiPhaiQuaGatewayVaLaAdmin() throws Exception {
        mockMvc.perform(get("/api/v1/catalog/movies").param("status", "NOW_SHOWING"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title").value("Phim Test"));

        mockMvc.perform(get("/api/v1/catalog/movies/khong-ton-tai")).andExpect(status().isNotFound());

        String body = """
                {"name":"Rạp Mới","address":"2 Đường B","city":"Đà Nẵng"}""";
        mockMvc.perform(post("/api/v1/catalog/cinemas").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/catalog/cinemas").contentType(MediaType.APPLICATION_JSON).content(body)
                        .header("X-Gateway-Secret", "test-gateway-secret").header("X-User-Role", "USER"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/catalog/cinemas").contentType(MediaType.APPLICATION_JSON).content(body)
                        .header("X-Gateway-Secret", "test-gateway-secret").header("X-User-Role", "ADMIN"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.city").value("Đà Nẵng"));
        mockMvc.perform(post("/api/v1/catalog/cinemas").contentType(MediaType.APPLICATION_JSON).content("{}")
                        .header("X-Gateway-Secret", "test-gateway-secret").header("X-User-Role", "ADMIN"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.name").exists());
    }

    @Test
    void apiQuanTri_chiAdminQuaGatewayMoiXemDuoc() throws Exception {
        mockMvc.perform(get("/api/v1/catalog/admin/overview")).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/catalog/admin/overview")
                        .header("X-Gateway-Secret", "test-gateway-secret").header("X-User-Role", "USER"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/catalog/admin/overview")
                        .header("X-Gateway-Secret", "test-gateway-secret").header("X-User-Role", "ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalMovies").isNumber());
        mockMvc.perform(get("/api/v1/catalog/admin/showtimes")
                        .header("X-Gateway-Secret", "test-gateway-secret").header("X-User-Role", "ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
        mockMvc.perform(get("/api/v1/catalog/admin/capacity/monthly")
                        .header("X-Gateway-Secret", "test-gateway-secret").header("X-User-Role", "ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
        mockMvc.perform(get("/api/v1/catalog/admin/capacity/monthly")
                        .header("X-Gateway-Secret", "test-gateway-secret").header("X-User-Role", "USER"))
                .andExpect(status().isForbidden());
    }

    @Test
    void duLieuMau_khongCoSuatTrungPhong() throws Exception {
        showtimeRepository.deleteAll();
        roomRepository.deleteAll();
        cinemaRepository.deleteAll();
        movieRepository.deleteAll();
        new DataSeeder(movieRepository, cinemaRepository, roomRepository, showtimeRepository, clock).run(null);

        assertThat(movieRepository.count()).isEqualTo(9);
        assertThat(cinemaRepository.count()).isEqualTo(3);
        List<Showtime> all = showtimeRepository.findAll();
        assertThat(all).isNotEmpty().allMatch(s -> s.getStartTime().isAfter(NOW));

        var byRoom = all.stream().collect(java.util.stream.Collectors.groupingBy(s -> s.getRoom().getId()));
        for (var list : byRoom.values()) {
            var sorted = list.stream().sorted(Comparator.comparing(Showtime::getStartTime)).toList();
            for (int i = 1; i < sorted.size(); i++) {
                assertThat(sorted.get(i).getStartTime()).isAfterOrEqualTo(sorted.get(i - 1).getEndTime());
            }
        }
    }
}
