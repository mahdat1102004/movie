package com.movie.booking_service.service;

import com.movie.booking_service.client.CatalogClient;
import com.movie.booking_service.client.SeatMapInfo;
import com.movie.booking_service.client.ShowtimeInfo;
import com.movie.booking_service.config.BookingProperties;
import com.movie.booking_service.dto.BookingResponse;
import com.movie.booking_service.dto.HoldSeatsRequest;
import com.movie.booking_service.dto.SeatStatus;
import com.movie.booking_service.dto.ShowtimeSeatMapResponse;
import com.movie.booking_service.entity.Booking;
import com.movie.booking_service.entity.BookingSeat;
import com.movie.booking_service.entity.BookingStatus;
import com.movie.booking_service.exception.BadRequestException;
import com.movie.booking_service.exception.ConflictException;
import com.movie.booking_service.exception.ForbiddenException;
import com.movie.booking_service.exception.ResourceNotFoundException;
import com.movie.booking_service.lock.SeatLockService;
import com.movie.booking_service.repository.BookingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class BookingService {

    private final BookingRepository bookingRepository;
    private final CatalogClient catalogClient;
    private final SeatLockService seatLockService;
    private final BookingProperties props;
    private final Clock clock;

    public ShowtimeSeatMapResponse seatMap(String showtimeId) {
        ShowtimeInfo showtime = catalogClient.getShowtime(showtimeId);
        SeatMapInfo room = catalogClient.getSeatMap(showtime.roomId());

        Set<String> booked = new HashSet<>(
                bookingRepository.findSeatIdsByShowtimeAndStatus(showtimeId, BookingStatus.PAID));
        Map<String, String> held = seatLockService.holders(showtimeId,
                room.seats().stream().map(SeatMapInfo.Seat::id).toList());

        List<ShowtimeSeatMapResponse.Seat> seats = room.seats().stream()
                .sorted(Comparator.comparing(SeatMapInfo.Seat::gridRow).thenComparing(SeatMapInfo.Seat::gridColumn))
                .map(s -> new ShowtimeSeatMapResponse.Seat(s.id(), s.rowName(), s.seatLabel(), s.seatType(),
                        s.gridRow(), s.gridColumn(), priceOf(showtime, s.seatType()),
                        booked.contains(s.id()) ? SeatStatus.BOOKED
                                : held.containsKey(s.id()) ? SeatStatus.HELD
                                : SeatStatus.AVAILABLE))
                .toList();

        return new ShowtimeSeatMapResponse(showtimeId, room.roomId(), room.roomName(),
                room.rowCount(), room.columnCount(), showtime.startTime(), bookingClosedReason(showtime) == null,
                props.maxSeats(), props.holdMinutes(), seats);
    }

    @Transactional
    public BookingResponse hold(String userId, HoldSeatsRequest request) {
        List<String> seatIds = request.seatIds();
        if (new HashSet<>(seatIds).size() != seatIds.size()) {
            throw new BadRequestException("Danh sách ghế bị trùng");
        }
        if (seatIds.size() > props.maxSeats()) {
            throw new BadRequestException("Mỗi lần chỉ được giữ tối đa " + props.maxSeats() + " ghế");
        }

        ShowtimeInfo showtime = catalogClient.getShowtime(request.showtimeId());
        String closedReason = bookingClosedReason(showtime);
        if (closedReason != null) throw new BadRequestException(closedReason);

        Map<String, SeatMapInfo.Seat> roomSeats = catalogClient.getSeatMap(showtime.roomId()).seats().stream()
                .collect(Collectors.toMap(SeatMapInfo.Seat::id, Function.identity()));
        List<SeatMapInfo.Seat> chosen = new ArrayList<>();
        for (String seatId : seatIds) {
            SeatMapInfo.Seat seat = roomSeats.get(seatId);
            if (seat == null) throw new BadRequestException("Ghế " + seatId + " không thuộc phòng của suất chiếu");
            chosen.add(seat);
        }

        if (bookingRepository.anySeatInStatus(showtime.id(), seatIds, BookingStatus.PAID)) {
            throw new ConflictException("Có ghế đã được người khác đặt, vui lòng chọn ghế khác");
        }

        LocalDateTime now = LocalDateTime.now(clock);
        for (Booking old : bookingRepository.findByUserIdAndShowtimeIdAndStatus(
                userId, showtime.id(), BookingStatus.PENDING)) {
            close(old, BookingStatus.CANCELLED, "Đã chọn lại ghế");
        }

        String bookingId = UUID.randomUUID().toString();
        Duration ttl = Duration.ofMinutes(props.holdMinutes());
        List<String> locked = new ArrayList<>();
        try {
            for (SeatMapInfo.Seat seat : chosen) {
                if (!seatLockService.lock(showtime.id(), seat.id(), bookingId, ttl)) {
                    throw new ConflictException("Ghế " + seat.seatLabel() + " vừa có người khác giữ, vui lòng chọn ghế khác");
                }
                locked.add(seat.id());
            }

            Booking booking = Booking.builder()
                    .id(bookingId)
                    .userId(userId)
                    .showtimeId(showtime.id())
                    .movieId(showtime.movieId())
                    .movieTitle(showtime.movieTitle())
                    .moviePosterUrl(showtime.moviePosterUrl())
                    .cinemaName(showtime.cinemaName())
                    .roomName(showtime.roomName())
                    .startTime(showtime.startTime())
                    .status(BookingStatus.PENDING)
                    .createdAt(now)
                    .expiresAt(now.plus(ttl))
                    .build();
            long total = 0;
            for (SeatMapInfo.Seat seat : chosen) {
                long price = priceOf(showtime, seat.seatType());
                booking.getSeats().add(BookingSeat.builder()
                        .booking(booking)
                        .seatId(seat.id())
                        .seatLabel(seat.seatLabel())
                        .seatType(seat.seatType())
                        .price(price)
                        .build());
                total += price;
            }
            booking.setTotalPrice(total);
            Booking saved = bookingRepository.save(booking);
            log.info("User {} giữ {} ghế suất {} (booking {})", userId, chosen.size(), showtime.id(), bookingId);
            return BookingResponse.from(saved, now);
        } catch (RuntimeException e) {
            seatLockService.release(showtime.id(), locked, bookingId);
            throw e;
        }
    }

    @Transactional
    public BookingResponse get(String userId, String bookingId) {
        Booking booking = findOwned(userId, bookingId);
        expireIfOverdue(booking);
        return BookingResponse.from(booking, LocalDateTime.now(clock));
    }

    @Transactional
    public BookingResponse cancel(String userId, String bookingId, String reason) {
        Booking booking = findOwned(userId, bookingId);
        expireIfOverdue(booking);
        if (booking.getStatus() != BookingStatus.PENDING) {
            throw new BadRequestException("Chỉ hủy được đơn đang giữ ghế (trạng thái hiện tại: " + booking.getStatus() + ")");
        }
        close(booking, BookingStatus.CANCELLED,
                reason == null || reason.isBlank() ? "Khách hủy giữ ghế" : reason.trim());
        return BookingResponse.from(booking, LocalDateTime.now(clock));
    }

    @Transactional
    public List<BookingResponse> myBookings(String userId) {
        List<Booking> bookings = bookingRepository.findByUserIdOrderByCreatedAtDesc(userId);
        bookings.forEach(this::expireIfOverdue);
        LocalDateTime now = LocalDateTime.now(clock);
        return bookings.stream().map(b -> BookingResponse.from(b, now)).toList();
    }

    @Transactional
    public int expireOverdue() {
        List<Booking> overdue = bookingRepository.findByStatusAndExpiresAtBefore(
                BookingStatus.PENDING, LocalDateTime.now(clock));
        overdue.forEach(b -> close(b, BookingStatus.EXPIRED, "Hết thời gian giữ ghế"));
        return overdue.size();
    }

    long priceOf(ShowtimeInfo showtime, String seatType) {
        long base = showtime.basePrice() == null ? 0 : showtime.basePrice();
        return "VIP".equalsIgnoreCase(seatType) ? base + props.vipSurcharge() : base;
    }

    private String bookingClosedReason(ShowtimeInfo showtime) {
        if (!"SCHEDULED".equalsIgnoreCase(showtime.status())) return "Suất chiếu đã bị hủy";
        LocalDateTime now = LocalDateTime.now(clock);
        if (showtime.startTime() == null || !showtime.startTime().isAfter(now)) return "Suất chiếu đã bắt đầu";
        if (!showtime.startTime().isAfter(now.plusMinutes(props.cutoffMinutes()))) {
            return "Đã ngừng bán vé (trước giờ chiếu " + props.cutoffMinutes() + " phút)";
        }
        return null;
    }

    private Booking findOwned(String userId, String bookingId) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("đơn đặt vé", bookingId));
        if (!booking.getUserId().equals(userId)) {
            throw new ForbiddenException("Bạn không có quyền xem đơn đặt vé này");
        }
        return booking;
    }

    private void expireIfOverdue(Booking booking) {
        if (booking.getStatus() == BookingStatus.PENDING
                && booking.getExpiresAt() != null
                && !booking.getExpiresAt().isAfter(LocalDateTime.now(clock))) {
            close(booking, BookingStatus.EXPIRED, "Hết thời gian giữ ghế");
        }
    }

    private void close(Booking booking, BookingStatus status, String reason) {
        booking.setStatus(status);
        booking.setCancelReason(reason);
        booking.setExpiresAt(null);
        seatLockService.release(booking.getShowtimeId(), booking.seatIds(), booking.getId());
    }
}
