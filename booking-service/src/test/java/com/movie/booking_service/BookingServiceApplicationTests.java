package com.movie.booking_service;

import com.movie.booking_service.client.CatalogClient;
import com.movie.booking_service.client.SeatMapInfo;
import com.movie.booking_service.client.ShowtimeInfo;
import com.movie.booking_service.dto.BookingResponse;
import com.movie.booking_service.dto.HoldSeatsRequest;
import com.movie.booking_service.dto.SeatStatus;
import com.movie.booking_service.dto.ShowtimeSeatMapResponse;
import com.movie.booking_service.entity.BookingStatus;
import com.movie.booking_service.entity.TicketType;
import com.movie.booking_service.exception.BadRequestException;
import com.movie.booking_service.exception.ConflictException;
import com.movie.booking_service.exception.ForbiddenException;
import com.movie.booking_service.repository.BookingRepository;
import com.movie.booking_service.service.BookingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static com.movie.booking_service.TestConfig.NOW;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestConfig.class)
class BookingServiceApplicationTests {
    static final String SHOWTIME = "st-1";
    static final String ROOM = "room-1";
    static final String ALICE = "user-alice";
    static final String BOB = "user-bob";

    @Autowired BookingService bookingService;
    @Autowired BookingRepository bookingRepository;
    @Autowired TestConfig.MutableClock clock;
    @Autowired TestConfig.InMemorySeatLockService locks;
    @Autowired MockMvc mockMvc;
    @MockitoBean CatalogClient catalogClient;

    @BeforeEach
    void setUp() {
        bookingRepository.deleteAll();
        locks.clear();
        clock.reset();
        mockShowtime(SHOWTIME, NOW.plusHours(3), "SCHEDULED");
        List<SeatMapInfo.Seat> seats = new ArrayList<>();
        for (int r = 1; r <= 3; r++) {
            String row = String.valueOf((char) ('A' + r - 1));
            for (int c = 1; c <= 4; c++) {
                seats.add(new SeatMapInfo.Seat(row + c, row, row + c, r == 3 ? "VIP" : "NORMAL", r, c));
            }
        }
        when(catalogClient.getSeatMap(ROOM)).thenReturn(new SeatMapInfo(ROOM, "Phòng 1", 3, 4, seats));
    }

    void mockShowtime(String id, LocalDateTime start, String status) {
        when(catalogClient.getShowtime(id)).thenReturn(new ShowtimeInfo(id,
                "movie-1", "Phim A", null, 120, "P",
                "cinema-1", "Rạp 1", "Địa chỉ", "Hà Nội",
                ROOM, "Phòng 1", start, start.plusMinutes(135), 80000L, status));
    }

    Map<String, SeatStatus> statuses() {
        return bookingService.seatMap(SHOWTIME).seats().stream()
                .collect(Collectors.toMap(ShowtimeSeatMapResponse.Seat::id, ShowtimeSeatMapResponse.Seat::status));
    }

    @Test
    void holdCreatesPendingBookingWithVipSurcharge() {
        BookingResponse b = bookingService.hold(ALICE, null, new HoldSeatsRequest(SHOWTIME, List.of("A1", "C2")));

        assertThat(b.status()).isEqualTo(BookingStatus.PENDING);
        assertThat(b.totalPrice()).isEqualTo(80000L + 100000L);
        assertThat(b.secondsLeft()).isEqualTo(600);
        assertThat(b.seats()).extracting(BookingResponse.Seat::seatLabel).containsExactly("A1", "C2");
        assertThat(statuses()).containsEntry("A1", SeatStatus.HELD).containsEntry("C2", SeatStatus.HELD)
                .containsEntry("A2", SeatStatus.AVAILABLE);
    }

    @Test
    void holdWithTicketTypesAppliesDiscountsAndChecksCounts() {
        List<SeatMapInfo.Seat> seats = new ArrayList<>(List.of(
                new SeatMapInfo.Seat("A1", "A", "A1", "NORMAL", 1, 1),
                new SeatMapInfo.Seat("A2", "A", "A2", "NORMAL", 1, 2),
                new SeatMapInfo.Seat("B1", "B", "B1", "VIP", 2, 1),
                new SeatMapInfo.Seat("D1", "D", "D1", "COUPLE", 3, 1)));
        when(catalogClient.getSeatMap(ROOM)).thenReturn(new SeatMapInfo(ROOM, "Phòng 1", 3, 4, seats));

        assertThat(bookingService.seatMap(SHOWTIME).ticketTypes())
                .extracting(ShowtimeSeatMapResponse.TicketOption::price)
                .containsExactly(80000L, 70000L, 65000L, 180000L);

        assertThatThrownBy(() -> bookingService.hold(ALICE, null, new HoldSeatsRequest(SHOWTIME,
                List.of("A1", "D1"), Map.of(TicketType.ADULT, 2))))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("vé đôi");

        BookingResponse b = bookingService.hold(ALICE, "alice", new HoldSeatsRequest(SHOWTIME,
                List.of("A1", "B1", "A2", "D1"),
                Map.of(TicketType.ADULT, 1, TicketType.STUDENT, 1, TicketType.SENIOR, 1, TicketType.COUPLE, 1)));

        assertThat(b.seats()).extracting(BookingResponse.Seat::ticketType)
                .containsExactly("ADULT", "STUDENT", "SENIOR", "COUPLE");
        assertThat(b.seats()).extracting(BookingResponse.Seat::price)
                .containsExactly(80000L, 90000L, 65000L, 180000L);
        assertThat(b.totalPrice()).isEqualTo(415000L);
    }

    @Test
    void sameSeatCannotBeHeldByTwoUsers() {
        bookingService.hold(ALICE, null, new HoldSeatsRequest(SHOWTIME, List.of("B2")));

        assertThatThrownBy(() -> bookingService.hold(BOB, null, new HoldSeatsRequest(SHOWTIME, List.of("B1", "B2"))))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("B2");
        assertThat(statuses()).containsEntry("B1", SeatStatus.AVAILABLE);
    }

    @Test
    void holdRejectsInvalidRequests() {
        assertThatThrownBy(() -> bookingService.hold(ALICE, null, new HoldSeatsRequest(SHOWTIME, List.of("Z9"))))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> bookingService.hold(ALICE, null, new HoldSeatsRequest(SHOWTIME, List.of("A1", "A1"))))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> bookingService.hold(ALICE, null, new HoldSeatsRequest(SHOWTIME,
                List.of("A1", "A2", "A3", "A4", "B1", "B2", "B3", "B4", "C1"))))
                .isInstanceOf(BadRequestException.class);

        mockShowtime("st-soon", NOW.plusMinutes(10), "SCHEDULED");
        assertThatThrownBy(() -> bookingService.hold(ALICE, null, new HoldSeatsRequest("st-soon", List.of("A1"))))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("ngừng bán");

        mockShowtime("st-cancelled", NOW.plusHours(5), "CANCELLED");
        assertThatThrownBy(() -> bookingService.hold(ALICE, null, new HoldSeatsRequest("st-cancelled", List.of("A1"))))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void cancelReleasesSeats() {
        BookingResponse b = bookingService.hold(ALICE, null, new HoldSeatsRequest(SHOWTIME, List.of("A1")));

        BookingResponse cancelled = bookingService.cancel(ALICE, b.id(), null);

        assertThat(cancelled.status()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(statuses()).containsEntry("A1", SeatStatus.AVAILABLE);
        assertThat(bookingService.hold(BOB, null, new HoldSeatsRequest(SHOWTIME, List.of("A1"))).status())
                .isEqualTo(BookingStatus.PENDING);
    }

    @Test
    void onlyOwnerCanViewOrCancel() {
        BookingResponse b = bookingService.hold(ALICE, null, new HoldSeatsRequest(SHOWTIME, List.of("A1")));

        assertThatThrownBy(() -> bookingService.get(BOB, b.id())).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> bookingService.cancel(BOB, b.id(), null)).isInstanceOf(ForbiddenException.class);
    }

    @Test
    void holdingAgainReplacesPreviousPendingBooking() {
        BookingResponse first = bookingService.hold(ALICE, null, new HoldSeatsRequest(SHOWTIME, List.of("A1", "A2")));
        BookingResponse second = bookingService.hold(ALICE, null, new HoldSeatsRequest(SHOWTIME, List.of("A2", "A3")));

        assertThat(bookingService.get(ALICE, first.id()).status()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(second.status()).isEqualTo(BookingStatus.PENDING);
        assertThat(statuses()).containsEntry("A1", SeatStatus.AVAILABLE).containsEntry("A3", SeatStatus.HELD);
    }

    @Test
    void overdueBookingsExpireAndFreeSeats() {
        BookingResponse b = bookingService.hold(ALICE, null, new HoldSeatsRequest(SHOWTIME, List.of("A1")));

        clock.advance(Duration.ofMinutes(11));

        assertThat(bookingService.expireOverdue()).isEqualTo(1);
        assertThat(bookingService.get(ALICE, b.id()).status()).isEqualTo(BookingStatus.EXPIRED);
        assertThat(statuses()).containsEntry("A1", SeatStatus.AVAILABLE);
        assertThatThrownBy(() -> bookingService.cancel(ALICE, b.id(), null)).isInstanceOf(BadRequestException.class);
    }

    @Test
    void seatMapIsPublicButHoldNeedsGateway() throws Exception {
        mockMvc.perform(get("/api/v1/booking/showtimes/" + SHOWTIME + "/seats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.seats.length()").value(12))
                .andExpect(jsonPath("$.bookable").value(true));

        String body = "{\"showtimeId\":\"" + SHOWTIME + "\",\"seatIds\":[\"A1\"]}";
        mockMvc.perform(post("/api/v1/booking/hold").contentType(MediaType.APPLICATION_JSON).content(body)
                        .header("X-User-Id", ALICE))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/booking/hold").contentType(MediaType.APPLICATION_JSON).content(body)
                        .header("X-Gateway-Secret", "test-gateway-secret").header("X-User-Id", ALICE)
                        .header("X-User-Name", "alice"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"));

        mockMvc.perform(post("/api/v1/booking/hold").contentType(MediaType.APPLICATION_JSON).content(body)
                        .header("X-Gateway-Secret", "test-gateway-secret").header("X-User-Id", BOB))
                .andExpect(status().isConflict());
    }

    @Test
    void quanTri_thongKeVaLichSu_chiChoAdmin() throws Exception {
        BookingResponse paid = bookingService.hold(ALICE, "alice", new HoldSeatsRequest(SHOWTIME, List.of("A1", "C1")));
        var booking = bookingRepository.findById(paid.id()).orElseThrow();
        booking.setStatus(BookingStatus.PAID);
        bookingRepository.save(booking);
        bookingService.hold(BOB, "bob", new HoldSeatsRequest(SHOWTIME, List.of("B1")));

        mockMvc.perform(get("/api/v1/booking/admin/stats")
                        .header("X-Gateway-Secret", "test-gateway-secret").header("X-User-Id", ALICE)
                        .header("X-User-Role", "USER"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/booking/admin/stats")
                        .header("X-Gateway-Secret", "test-gateway-secret").header("X-User-Id", "admin")
                        .header("X-User-Role", "ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.revenue").value(paid.totalPrice()))
                .andExpect(jsonPath("$.ticketsSold").value(2))
                .andExpect(jsonPath("$.paidBookings").value(1))
                .andExpect(jsonPath("$.pendingBookings").value(1))
                .andExpect(jsonPath("$.topMovies[0].movieTitle").value("Phim A"));

        mockMvc.perform(get("/api/v1/booking/admin/bookings").param("keyword", "bob")
                        .header("X-Gateway-Secret", "test-gateway-secret").header("X-User-Id", "admin")
                        .header("X-User-Role", "ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].userName").value("bob"))
                .andExpect(jsonPath("$.content[0].seats[0]").value("B1"))
                .andExpect(jsonPath("$.content[0].tickets").value("1 Người lớn"));

        mockMvc.perform(get("/api/v1/booking/admin/analytics")
                        .param("from", NOW.toLocalDate().toString())
                        .param("to", NOW.toLocalDate().plusDays(1).toString())
                        .header("X-Gateway-Secret", "test-gateway-secret").header("X-User-Id", "admin")
                        .header("X-User-Role", "ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.showtimes[0].showtimeId").value(SHOWTIME))
                .andExpect(jsonPath("$.showtimes[0].tickets").value(2))
                .andExpect(jsonPath("$.showtimes[0].revenue").value(paid.totalPrice()))
                .andExpect(jsonPath("$.ticketMix[0].code").value("ADULT"))
                .andExpect(jsonPath("$.ticketMix[0].tickets").value(2))
                .andExpect(jsonPath("$.customers.buyers").value(1))
                .andExpect(jsonPath("$.customers.repeatBuyers").value(0));

        mockMvc.perform(get("/api/v1/booking/admin/breakdown")
                        .param("from", NOW.toLocalDate().toString())
                        .param("to", NOW.toLocalDate().plusDays(1).toString())
                        .header("X-Gateway-Secret", "test-gateway-secret").header("X-User-Id", "admin")
                        .header("X-User-Role", "ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rows.length()").value(1))
                .andExpect(jsonPath("$.rows[0].tickets").value(2))
                .andExpect(jsonPath("$.rows[0].revenue").value(paid.totalPrice()));
    }
}
