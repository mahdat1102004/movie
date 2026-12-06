package com.movie.booking_service;

import com.movie.booking_service.client.CatalogClient;
import com.movie.booking_service.client.SeatMapInfo;
import com.movie.booking_service.client.ShowtimeInfo;
import com.movie.booking_service.dto.BookingResponse;
import com.movie.booking_service.dto.HoldSeatsRequest;
import com.movie.booking_service.dto.SeatStatus;
import com.movie.booking_service.dto.ShowtimeSeatMapResponse;
import com.movie.booking_service.entity.BookingStatus;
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
        BookingResponse b = bookingService.hold(ALICE, new HoldSeatsRequest(SHOWTIME, List.of("A1", "C2")));

        assertThat(b.status()).isEqualTo(BookingStatus.PENDING);
        assertThat(b.totalPrice()).isEqualTo(80000L + 100000L);
        assertThat(b.secondsLeft()).isEqualTo(600);
        assertThat(b.seats()).extracting(BookingResponse.Seat::seatLabel).containsExactly("A1", "C2");
        assertThat(statuses()).containsEntry("A1", SeatStatus.HELD).containsEntry("C2", SeatStatus.HELD)
                .containsEntry("A2", SeatStatus.AVAILABLE);
    }

    @Test
    void sameSeatCannotBeHeldByTwoUsers() {
        bookingService.hold(ALICE, new HoldSeatsRequest(SHOWTIME, List.of("B2")));

        assertThatThrownBy(() -> bookingService.hold(BOB, new HoldSeatsRequest(SHOWTIME, List.of("B1", "B2"))))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("B2");
        assertThat(statuses()).containsEntry("B1", SeatStatus.AVAILABLE);
    }

    @Test
    void holdRejectsInvalidRequests() {
        assertThatThrownBy(() -> bookingService.hold(ALICE, new HoldSeatsRequest(SHOWTIME, List.of("Z9"))))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> bookingService.hold(ALICE, new HoldSeatsRequest(SHOWTIME, List.of("A1", "A1"))))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> bookingService.hold(ALICE, new HoldSeatsRequest(SHOWTIME,
                List.of("A1", "A2", "A3", "A4", "B1", "B2", "B3", "B4", "C1"))))
                .isInstanceOf(BadRequestException.class);

        mockShowtime("st-soon", NOW.plusMinutes(10), "SCHEDULED");
        assertThatThrownBy(() -> bookingService.hold(ALICE, new HoldSeatsRequest("st-soon", List.of("A1"))))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("ngừng bán");

        mockShowtime("st-cancelled", NOW.plusHours(5), "CANCELLED");
        assertThatThrownBy(() -> bookingService.hold(ALICE, new HoldSeatsRequest("st-cancelled", List.of("A1"))))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void cancelReleasesSeats() {
        BookingResponse b = bookingService.hold(ALICE, new HoldSeatsRequest(SHOWTIME, List.of("A1")));

        BookingResponse cancelled = bookingService.cancel(ALICE, b.id(), null);

        assertThat(cancelled.status()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(statuses()).containsEntry("A1", SeatStatus.AVAILABLE);
        assertThat(bookingService.hold(BOB, new HoldSeatsRequest(SHOWTIME, List.of("A1"))).status())
                .isEqualTo(BookingStatus.PENDING);
    }

    @Test
    void onlyOwnerCanViewOrCancel() {
        BookingResponse b = bookingService.hold(ALICE, new HoldSeatsRequest(SHOWTIME, List.of("A1")));

        assertThatThrownBy(() -> bookingService.get(BOB, b.id())).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> bookingService.cancel(BOB, b.id(), null)).isInstanceOf(ForbiddenException.class);
    }

    @Test
    void holdingAgainReplacesPreviousPendingBooking() {
        BookingResponse first = bookingService.hold(ALICE, new HoldSeatsRequest(SHOWTIME, List.of("A1", "A2")));
        BookingResponse second = bookingService.hold(ALICE, new HoldSeatsRequest(SHOWTIME, List.of("A2", "A3")));

        assertThat(bookingService.get(ALICE, first.id()).status()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(second.status()).isEqualTo(BookingStatus.PENDING);
        assertThat(statuses()).containsEntry("A1", SeatStatus.AVAILABLE).containsEntry("A3", SeatStatus.HELD);
    }

    @Test
    void overdueBookingsExpireAndFreeSeats() {
        BookingResponse b = bookingService.hold(ALICE, new HoldSeatsRequest(SHOWTIME, List.of("A1")));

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
                        .header("X-Gateway-Secret", "test-gateway-secret").header("X-User-Id", ALICE))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"));

        mockMvc.perform(post("/api/v1/booking/hold").contentType(MediaType.APPLICATION_JSON).content(body)
                        .header("X-Gateway-Secret", "test-gateway-secret").header("X-User-Id", BOB))
                .andExpect(status().isConflict());
    }
}
