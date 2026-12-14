package com.movie.booking_service;

import com.movie.booking_service.client.CatalogClient;
import com.movie.booking_service.client.SeatMapInfo;
import com.movie.booking_service.client.ShowtimeInfo;
import com.movie.booking_service.dto.BookingResponse;
import com.movie.booking_service.dto.HoldSeatsRequest;
import com.movie.booking_service.dto.SeatStatus;
import com.movie.booking_service.dto.ShowtimeSeatMapResponse;
import com.movie.booking_service.entity.BookingSeat;
import com.movie.booking_service.entity.BookingStatus;
import com.movie.booking_service.entity.TicketType;
import com.movie.booking_service.exception.BadRequestException;
import com.movie.booking_service.exception.ConflictException;
import com.movie.booking_service.exception.ForbiddenException;
import com.movie.booking_service.repository.BookingRepository;
import com.movie.booking_service.messaging.PaymentEvent;
import com.movie.booking_service.service.BookingCommands;
import com.movie.booking_service.service.BookingService;
import com.movie.booking_service.service.PaymentResultHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessException;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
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
    @Autowired TestConfig.RecordingPublisher events;
    @Autowired PaymentResultHandler paymentHandler;
    @Autowired BookingCommands bookingCommands;
    @MockitoBean CatalogClient catalogClient;

    @BeforeEach
    void setUp() {
        bookingRepository.deleteAll();
        locks.clear();
        clock.reset();
        events.events.clear();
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

        assertThat(b.seats().stream().collect(Collectors.toMap(BookingResponse.Seat::seatLabel,
                s -> s.ticketType() + ":" + s.price())))
                .containsExactlyInAnyOrderEntriesOf(Map.of("A1", "ADULT:80000", "B1", "STUDENT:90000",
                        "A2", "SENIOR:65000", "D1", "COUPLE:180000"));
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

    int raceForSeat(String seatId, int players) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(players);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> results = new ArrayList<>();
        for (int i = 0; i < players; i++) {
            String user = "racer-" + i;
            results.add(pool.submit(() -> {
                start.await();
                try {
                    bookingService.hold(user, user, new HoldSeatsRequest(SHOWTIME, List.of(seatId)));
                    return true;
                } catch (ConflictException | DataAccessException e) {
                    return false;
                }
            }));
        }
        start.countDown();
        int wins = 0;
        for (Future<Boolean> f : results) if (f.get(30, TimeUnit.SECONDS)) wins++;
        pool.shutdown();
        return wins;
    }

    long activeHolds(String seatId) {
        return bookingRepository.findAll().stream()
                .flatMap(b -> b.getSeats().stream())
                .filter(s -> BookingSeat.activeKey(SHOWTIME, seatId).equals(s.getActiveKey()))
                .count();
    }

    @Test
    void manyUsersRaceForSameSeat_onlyOneWins() throws Exception {
        assertThat(raceForSeat("A1", 12)).isEqualTo(1);
        assertThat(activeHolds("A1")).isEqualTo(1);
        assertThat(statuses()).containsEntry("A1", SeatStatus.HELD);
    }

    @Test
    void databaseStillBlocksDoubleBookingWhenRedisLosesTheHold() throws Exception {
        locks.bypass = true;
        bookingService.hold(ALICE, null, new HoldSeatsRequest(SHOWTIME, List.of("A1")));
        assertThatThrownBy(() -> bookingService.hold(BOB, null, new HoldSeatsRequest(SHOWTIME, List.of("A2", "A1"))))
                .isInstanceOf(ConflictException.class).hasMessageContaining("A1");

        assertThat(raceForSeat("B1", 8)).isEqualTo(1);
        assertThat(activeHolds("B1")).isEqualTo(1);
    }

    @Test
    void lastSeatTwoCustomers40msApart_onlyOnePaysAndGetsTicket() throws Exception {
        List<String> others = statuses().keySet().stream().filter(id -> !id.equals("C3")).sorted().toList();
        bookingService.hold("full-house", null, new HoldSeatsRequest(SHOWTIME, others.subList(0, 8)));
        bookingService.hold("full-house-2", null, new HoldSeatsRequest(SHOWTIME, others.subList(8, others.size())));
        assertThat(statuses().values().stream().filter(s -> s == SeatStatus.AVAILABLE)).hasSize(1);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        Future<Object> a = pool.submit(() -> attempt(ALICE, 0));
        Future<Object> b = pool.submit(() -> attempt(BOB, 40));
        List<Object> outcomes = List.of(a.get(30, TimeUnit.SECONDS), b.get(30, TimeUnit.SECONDS));
        pool.shutdown();

        assertThat(outcomes).filteredOn(o -> o instanceof BookingResponse).hasSize(1);
        assertThat(outcomes).filteredOn(o -> o instanceof String).singleElement().asString().contains("C3");
        assertThat(bookingRepository.findAll().stream().filter(x -> x.getStatus() == BookingStatus.PAID)).hasSize(1);
        assertThat(activeHolds("C3")).isEqualTo(1);
        assertThat(statuses()).containsEntry("C3", SeatStatus.BOOKED);
    }

    Object attempt(String user, long delayMs) throws InterruptedException {
        Thread.sleep(delayMs);
        try {
            BookingResponse held = bookingService.hold(user, user, new HoldSeatsRequest(SHOWTIME, List.of("C3")));
            bookingService.startPayment(user, held.id());
            return bookingService.confirmPayment(user, held.id(), user + "-pay");
        } catch (ConflictException | DataAccessException e) {
            return e.getMessage();
        }
    }

    @Test
    void multiSeatHoldIsAllOrNothing() {
        bookingService.hold(ALICE, null, new HoldSeatsRequest(SHOWTIME, List.of("A3")));

        assertThatThrownBy(() -> bookingService.hold(BOB, null, new HoldSeatsRequest(SHOWTIME, List.of("A1", "A2", "A3"))))
                .isInstanceOf(ConflictException.class).hasMessageContaining("A3");
        assertThat(statuses()).containsEntry("A1", SeatStatus.AVAILABLE).containsEntry("A2", SeatStatus.AVAILABLE);
    }

    @Test
    void paymentFlowShowsPayingSeatsAndIsIdempotent() {
        BookingResponse b = bookingService.hold(ALICE, null, new HoldSeatsRequest(SHOWTIME, List.of("A1", "A2")));
        clock.advance(Duration.ofMinutes(8));

        BookingResponse paying = bookingService.startPayment(ALICE, b.id());
        assertThat(paying.status()).isEqualTo(BookingStatus.PAYING);
        assertThat(paying.secondsLeft()).isEqualTo(900);
        assertThat(bookingService.startPayment(ALICE, b.id()).status()).isEqualTo(BookingStatus.PAYING);
        assertThat(statuses()).containsEntry("A1", SeatStatus.PAYING).containsEntry("A3", SeatStatus.AVAILABLE);
        assertThatThrownBy(() -> bookingService.hold(BOB, null, new HoldSeatsRequest(SHOWTIME, List.of("A2"))))
                .isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> bookingService.confirmPayment(BOB, b.id(), null)).isInstanceOf(ForbiddenException.class);

        clock.advance(Duration.ofMinutes(4));
        BookingResponse paid = bookingService.confirmPayment(ALICE, b.id(), "MOMO-123");
        assertThat(paid.status()).isEqualTo(BookingStatus.PAID);
        assertThat(paid.paymentRef()).isEqualTo("MOMO-123");
        assertThat(bookingService.confirmPayment(ALICE, b.id(), "MOMO-999").paymentRef()).isEqualTo("MOMO-123");
        assertThat(statuses()).containsEntry("A1", SeatStatus.BOOKED).containsEntry("A2", SeatStatus.BOOKED);

        clock.advance(Duration.ofHours(1));
        assertThatThrownBy(() -> bookingService.hold(BOB, null, new HoldSeatsRequest(SHOWTIME, List.of("A2"))))
                .isInstanceOf(ConflictException.class).hasMessageContaining("đã được người khác đặt");
    }

    @Test
    void unpaidBookingExpiresAndSeatsReturn() {
        BookingResponse b = bookingService.hold(ALICE, null, new HoldSeatsRequest(SHOWTIME, List.of("A1")));
        assertThatThrownBy(() -> bookingService.confirmPayment(ALICE, b.id(), null)).isInstanceOf(BadRequestException.class);
        bookingService.startPayment(ALICE, b.id());

        clock.advance(Duration.ofMinutes(16));
        assertThatThrownBy(() -> bookingService.confirmPayment(ALICE, b.id(), null))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("hết hạn");
        assertThat(bookingService.get(ALICE, b.id()).status()).isEqualTo(BookingStatus.EXPIRED);
        assertThat(statuses()).containsEntry("A1", SeatStatus.AVAILABLE);
        assertThat(bookingService.hold(BOB, null, new HoldSeatsRequest(SHOWTIME, List.of("A1"))).status())
                .isEqualTo(BookingStatus.PENDING);
    }

    @Test
    void expiredHoldDoesNotBlockNextCustomerBeforeCleanupJobRuns() {
        bookingService.hold(ALICE, null, new HoldSeatsRequest(SHOWTIME, List.of("A1")));
        clock.advance(Duration.ofMinutes(11));

        assertThat(bookingService.hold(BOB, null, new HoldSeatsRequest(SHOWTIME, List.of("A1"))).status())
                .isEqualTo(BookingStatus.PENDING);
        assertThat(activeHolds("A1")).isEqualTo(1);
    }

    @Test
    void confirmFailsWhenSeatHoldWasLost() {
        BookingResponse b = bookingService.hold(ALICE, null, new HoldSeatsRequest(SHOWTIME, List.of("A1")));
        bookingService.startPayment(ALICE, b.id());
        locks.drop(SHOWTIME, "A1");

        assertThatThrownBy(() -> bookingService.confirmPayment(ALICE, b.id(), null)).isInstanceOf(ConflictException.class);
        assertThat(bookingService.get(ALICE, b.id()).status()).isEqualTo(BookingStatus.EXPIRED);
        assertThat(activeHolds("A1")).isZero();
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

    PaymentEvent paid(String bookingId, String txnRef) {
        return new PaymentEvent("e-" + txnRef, "payment.succeeded", "p-1", txnRef, bookingId, ALICE, 0L, "1400" + txnRef.hashCode(), "NCB", "IPN", null, null);
    }

    @Test
    void vnpayThanhCong_xacNhanVeVaPhatSuKien() {
        BookingResponse b = bookingService.hold(ALICE, "alice", new HoldSeatsRequest(SHOWTIME, List.of("A1", "A2")));
        bookingService.startPayment(ALICE, b.id(), "TXN1");

        paymentHandler.onPaymentSucceeded(paid(b.id(), "TXN1"));
        paymentHandler.onPaymentSucceeded(paid(b.id(), "TXN1"));

        BookingResponse after = bookingService.get(ALICE, b.id());
        assertThat(after.status()).isEqualTo(BookingStatus.PAID);
        assertThat(after.paymentRef()).startsWith("VNPAY-");
        assertThat(after.ticketCode()).startsWith("CINETICKET-");
        assertThat(after.cancellable()).isTrue();
        assertThat(statuses()).containsEntry("A1", SeatStatus.BOOKED);
        assertThat(events.events).extracting(e -> e.type()).containsExactly("booking.confirmed", "booking.confirmed");
    }

    @Test
    void tienVeSauKhiHetGio_gheConTrong_thiNhanLaiGhe() {
        BookingResponse b = bookingService.hold(ALICE, null, new HoldSeatsRequest(SHOWTIME, List.of("A1")));
        bookingService.startPayment(ALICE, b.id(), "TXN2");
        clock.advance(Duration.ofMinutes(16));
        bookingService.expireOverdue();
        assertThat(bookingService.get(ALICE, b.id()).status()).isEqualTo(BookingStatus.EXPIRED);

        paymentHandler.onPaymentSucceeded(paid(b.id(), "TXN2"));

        assertThat(bookingService.get(ALICE, b.id()).status()).isEqualTo(BookingStatus.PAID);
        assertThat(activeHolds("A1")).isEqualTo(1);
    }

    @Test
    void tienVeSauKhiGheDaBiNguoiKhacDat_thiYeuCauHoanTien() {
        BookingResponse b = bookingService.hold(ALICE, null, new HoldSeatsRequest(SHOWTIME, List.of("A1")));
        bookingService.startPayment(ALICE, b.id(), "TXN3");
        clock.advance(Duration.ofMinutes(16));
        BookingResponse bob = bookingService.hold(BOB, null, new HoldSeatsRequest(SHOWTIME, List.of("A1")));
        bookingService.startPayment(BOB, bob.id(), "TXN4");
        paymentHandler.onPaymentSucceeded(new PaymentEvent("e", "payment.succeeded", "p", "TXN4", bob.id(), BOB, 0L, "9", "NCB", "IPN", null, null));

        paymentHandler.onPaymentSucceeded(paid(b.id(), "TXN3"));

        BookingResponse alice = bookingService.get(ALICE, b.id());
        assertThat(alice.status()).isEqualTo(BookingStatus.EXPIRED);
        assertThat(alice.refundStatus()).isEqualTo("PENDING");
        assertThat(events.events).anySatisfy(e -> {
            assertThat(e.type()).isEqualTo("booking.refund-requested");
            assertThat(e.kind()).isEqualTo("SEAT_RELEASED");
            assertThat(e.txnRef()).isEqualTo("TXN3");
        });
        paymentHandler.onRefunded(new PaymentEvent("r", "payment.refunded", "p", "TXN3", b.id(), ALICE, 0L, null, null, "AUTO", null, null));
        assertThat(bookingService.get(ALICE, b.id()).refundStatus()).isEqualTo("DONE");
    }

    @Test
    void thanhToanThatBai_huyDonVaNhaGhe_boQuaGiaoDichCu() {
        BookingResponse b = bookingService.hold(ALICE, null, new HoldSeatsRequest(SHOWTIME, List.of("A1")));
        bookingService.startPayment(ALICE, b.id(), "TXN-NEW");

        paymentHandler.onPaymentFailed(new PaymentEvent("f", "payment.failed", "p", "TXN-OLD", b.id(), ALICE, 0L, null, null, "IPN", "24", null));
        assertThat(bookingService.get(ALICE, b.id()).status()).isEqualTo(BookingStatus.PAYING);

        paymentHandler.onPaymentFailed(new PaymentEvent("f", "payment.failed", "p", "TXN-NEW", b.id(), ALICE, 0L, null, null, "IPN", "24", null));
        assertThat(bookingService.get(ALICE, b.id()).status()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(statuses()).containsEntry("A1", SeatStatus.AVAILABLE);
    }

    @Test
    void khachHuyVeDaThanhToan_truocGioChieu_thiNhaGheVaYeuCauHoanTien() {
        BookingResponse b = bookingService.hold(ALICE, null, new HoldSeatsRequest(SHOWTIME, List.of("A1")));
        bookingService.startPayment(ALICE, b.id(), "TXN5");
        paymentHandler.onPaymentSucceeded(paid(b.id(), "TXN5"));
        events.events.clear();

        BookingResponse cancelled = bookingCommands.cancel(ALICE, b.id(), null);

        assertThat(cancelled.status()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(cancelled.refundStatus()).isEqualTo("PENDING");
        assertThat(statuses()).containsEntry("A1", SeatStatus.AVAILABLE);
        assertThat(events.events).singleElement().satisfies(e -> {
            assertThat(e.kind()).isEqualTo("CUSTOMER_CANCEL");
            assertThat(e.txnRef()).isEqualTo("TXN5");
        });
        paymentHandler.onPaymentSucceeded(paid(b.id(), "TXN5"));
        assertThat(bookingService.get(ALICE, b.id()).status()).isEqualTo(BookingStatus.CANCELLED);
    }

    @Test
    void khongHuyDuocVeSatGioChieu() {
        BookingResponse b = bookingService.hold(ALICE, null, new HoldSeatsRequest(SHOWTIME, List.of("A1")));
        bookingService.startPayment(ALICE, b.id(), "TXN6");
        paymentHandler.onPaymentSucceeded(paid(b.id(), "TXN6"));
        clock.advance(Duration.ofMinutes(160));

        assertThat(bookingService.get(ALICE, b.id()).cancellable()).isFalse();
        assertThatThrownBy(() -> bookingCommands.cancel(ALICE, b.id(), null))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("30 phút");
    }

    @Test
    void apiNoiBo_canKhoaNoiBo() throws Exception {
        BookingResponse b = bookingService.hold(ALICE, null, new HoldSeatsRequest(SHOWTIME, List.of("A1")));
        mockMvc.perform(get("/internal/bookings/" + b.id())).andExpect(status().isForbidden());
        mockMvc.perform(get("/internal/bookings/" + b.id()).header("X-Internal-Secret", "sai"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/internal/bookings/" + b.id() + "/payment-start")
                        .header("X-Internal-Secret", "test-internal-secret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":\"" + ALICE + "\",\"txnRef\":\"TXN7\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAYING"))
                .andExpect(jsonPath("$.paymentTxnRef").value("TXN7"))
                .andExpect(jsonPath("$.userId").value(ALICE));
    }
}
