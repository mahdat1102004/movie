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
import com.movie.booking_service.entity.RefundStatus;
import com.movie.booking_service.entity.TicketType;
import com.movie.booking_service.exception.BadRequestException;
import com.movie.booking_service.exception.ConflictException;
import com.movie.booking_service.exception.ForbiddenException;
import com.movie.booking_service.exception.ResourceNotFoundException;
import com.movie.booking_service.lock.SeatLockService;
import com.movie.booking_service.repository.BookingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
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
        Set<String> paying = new HashSet<>(bookingRepository.findIdsByShowtimeAndStatus(showtimeId, BookingStatus.PAYING));

        List<ShowtimeSeatMapResponse.Seat> seats = room.seats().stream()
                .sorted(Comparator.comparing(SeatMapInfo.Seat::gridRow).thenComparing(SeatMapInfo.Seat::gridColumn))
                .map(s -> new ShowtimeSeatMapResponse.Seat(s.id(), s.rowName(), s.seatLabel(), s.seatType(),
                        s.gridRow(), s.gridColumn(), priceOf(showtime, s.seatType()),
                        booked.contains(s.id()) ? SeatStatus.BOOKED
                                : !held.containsKey(s.id()) ? SeatStatus.AVAILABLE
                                : paying.contains(held.get(s.id())) ? SeatStatus.PAYING
                                : SeatStatus.HELD))
                .toList();

        return new ShowtimeSeatMapResponse(showtimeId, room.roomId(), room.roomName(),
                room.rowCount(), room.columnCount(), showtime.startTime(), bookingClosedReason(showtime) == null,
                props.maxSeats(), props.holdMinutes(), props.vipSurcharge(), ticketOptions(showtime), seats);
    }

    public List<ShowtimeSeatMapResponse.TicketOption> ticketOptions(ShowtimeInfo showtime) {
        return Arrays.stream(TicketType.values())
                .map(t -> new ShowtimeSeatMapResponse.TicketOption(t.name(), t.label(), t.couple(),
                        priceOf(showtime, t.couple() ? "COUPLE" : "NORMAL", t)))
                .toList();
    }

    @Transactional
    public BookingResponse hold(String userId, String userName, HoldSeatsRequest request) {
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

        List<TicketType> ticketTypes = assignTicketTypes(chosen, request.tickets());

        LocalDateTime now = LocalDateTime.now(clock);
        for (Booking old : bookingRepository.findByUserIdAndShowtimeIdAndStatus(
                userId, showtime.id(), BookingStatus.PENDING)) {
            close(old, BookingStatus.CANCELLED, "Đã chọn lại ghế");
        }
        List<String> sortedSeatIds = seatIds.stream().sorted().toList();
        ensureSeatsFree(showtime.id(), sortedSeatIds, now);
        bookingRepository.flush();

        String bookingId = UUID.randomUUID().toString();
        Duration ttl = Duration.ofMinutes(props.holdMinutes());
        String taken = seatLockService.lockAll(showtime.id(), sortedSeatIds, bookingId, ttl);
        if (taken != null) {
            throw new ConflictException("Ghế " + roomSeats.get(taken).seatLabel()
                    + " vừa có người khác giữ, vui lòng chọn ghế khác");
        }
        try {
            Booking booking = Booking.builder()
                    .id(bookingId)
                    .userId(userId)
                    .userName(userName == null || userName.isBlank() ? null : userName)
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
            List<Integer> order = new ArrayList<>();
            for (int i = 0; i < chosen.size(); i++) order.add(i);
            order.sort(Comparator.comparing(i -> chosen.get(i).id()));
            for (int i : order) {
                SeatMapInfo.Seat seat = chosen.get(i);
                TicketType type = ticketTypes.get(i);
                long price = priceOf(showtime, seat.seatType(), type);
                booking.getSeats().add(BookingSeat.builder()
                        .booking(booking)
                        .seatId(seat.id())
                        .seatLabel(seat.seatLabel())
                        .seatType(seat.seatType())
                        .ticketType(type)
                        .price(price)
                        .activeKey(BookingSeat.activeKey(showtime.id(), seat.id()))
                        .build());
                total += price;
            }
            booking.setTotalPrice(total);
            Booking saved = bookingRepository.saveAndFlush(booking);
            log.info("User {} giữ {} ghế suất {} (booking {})", userId, chosen.size(), showtime.id(), bookingId);
            return BookingResponse.from(saved, now);
        } catch (DataIntegrityViolationException e) {
            seatLockService.release(showtime.id(), seatIds, bookingId);
            throw new ConflictException("Có ghế vừa được người khác giữ, vui lòng chọn ghế khác");
        } catch (RuntimeException e) {
            seatLockService.release(showtime.id(), seatIds, bookingId);
            throw e;
        }
    }

    @Transactional(noRollbackFor = ConflictException.class)
    public BookingResponse startPayment(String userId, String bookingId) {
        return startPayment(userId, bookingId, null);
    }

    @Transactional(noRollbackFor = ConflictException.class)
    public BookingResponse startPayment(String userId, String bookingId, String txnRef) {
        Booking booking = findOwned(userId, bookingId);
        expireIfOverdue(booking);
        LocalDateTime now = LocalDateTime.now(clock);
        if (booking.getStatus() == BookingStatus.PAID) {
            return BookingResponse.from(booking, now);
        }
        if (booking.getStatus() == BookingStatus.PAYING) {
            if (txnRef != null) booking.setPaymentTxnRef(txnRef);
            return BookingResponse.from(booking, now);
        }
        if (booking.getStatus() != BookingStatus.PENDING) {
            throw new BadRequestException("Đơn đã hết hạn hoặc đã hủy, vui lòng chọn ghế lại");
        }
        LocalDateTime until = now.plusMinutes(props.paymentMinutes());
        if (booking.getExpiresAt() != null && booking.getExpiresAt().isAfter(until)) until = booking.getExpiresAt();
        if (!seatLockService.extend(booking.getShowtimeId(), booking.seatIds(), booking.getId(), Duration.between(now, until))) {
            close(booking, BookingStatus.EXPIRED, "Ghế không còn được giữ");
            throw new ConflictException("Ghế không còn được giữ cho bạn, vui lòng chọn ghế lại");
        }
        booking.setStatus(BookingStatus.PAYING);
        booking.setExpiresAt(until);
        if (txnRef != null) booking.setPaymentTxnRef(txnRef);
        log.info("Booking {} bắt đầu thanh toán, giữ ghế tới {}", bookingId, until);
        return BookingResponse.from(bookingRepository.saveAndFlush(booking), now);
    }

    @Transactional(noRollbackFor = ConflictException.class)
    public BookingResponse confirmPayment(String userId, String bookingId, String paymentRef) {
        Booking booking = findOwned(userId, bookingId);
        LocalDateTime now = LocalDateTime.now(clock);
        if (booking.getStatus() == BookingStatus.PAID) return BookingResponse.from(booking, now);
        expireIfOverdue(booking);
        if (booking.getStatus() == BookingStatus.PENDING) {
            throw new BadRequestException("Đơn chưa vào bước thanh toán");
        }
        if (booking.getStatus() != BookingStatus.PAYING) {
            throw new BadRequestException("Đơn đã hết hạn thanh toán hoặc đã hủy, vui lòng chọn ghế lại");
        }
        Map<String, String> holders = seatLockService.holders(booking.getShowtimeId(), booking.seatIds());
        boolean ownsAll = booking.seatIds().stream().allMatch(id -> booking.getId().equals(holders.get(id)));
        if (!ownsAll) {
            close(booking, BookingStatus.EXPIRED, "Ghế không còn được giữ khi thanh toán");
            throw new ConflictException("Ghế không còn được giữ cho bạn, vui lòng chọn ghế lại");
        }
        booking.setStatus(BookingStatus.PAID);
        booking.setPaidAt(now);
        booking.setPaymentRef(paymentRef == null || paymentRef.isBlank()
                ? "DEMO-" + booking.getId().substring(0, 8).toUpperCase() : paymentRef.trim());
        booking.setExpiresAt(null);
        Booking saved = bookingRepository.saveAndFlush(booking);
        seatLockService.release(booking.getShowtimeId(), booking.seatIds(), booking.getId());
        log.info("Booking {} đã thanh toán ({})", bookingId, saved.getPaymentRef());
        return BookingResponse.from(saved, now);
    }

    private void ensureSeatsFree(String showtimeId, List<String> seatIds, LocalDateTime now) {
        List<String> keys = seatIds.stream().map(id -> BookingSeat.activeKey(showtimeId, id)).toList();
        for (BookingSeat seat : bookingRepository.findActiveSeats(keys)) {
            Booking other = seat.getBooking();
            if (other.getStatus().holdsSeats() && isOverdue(other, now)) {
                close(other, BookingStatus.EXPIRED, "Hết thời gian giữ ghế");
                continue;
            }
            throw new ConflictException("Ghế " + seat.getSeatLabel() + switch (other.getStatus()) {
                case PAID -> " đã được người khác đặt";
                case PAYING -> " đang có người thanh toán";
                default -> " đang có người khác giữ";
            } + ", vui lòng chọn ghế khác");
        }
    }

    @Transactional
    public BookingResponse get(String userId, String bookingId) {
        Booking booking = findOwned(userId, bookingId);
        expireIfOverdue(booking);
        return BookingResponse.from(booking, LocalDateTime.now(clock), props.cancelCutoffMinutes());
    }

    @Transactional
    public BookingResponse cancel(String userId, String bookingId, String reason) {
        Booking booking = findOwned(userId, bookingId);
        expireIfOverdue(booking);
        if (booking.getStatus() == BookingStatus.PAID) {
            return cancelPaid(booking, reason);
        }
        if (!booking.getStatus().holdsSeats()) {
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
        return bookings.stream().map(b -> BookingResponse.from(b, now, props.cancelCutoffMinutes())).toList();
    }

    private BookingResponse cancelPaid(Booking booking, String reason) {
        LocalDateTime now = LocalDateTime.now(clock);
        if (booking.getStartTime() == null || !now.isBefore(booking.getStartTime().minusMinutes(props.cancelCutoffMinutes()))) {
            throw new BadRequestException("Chỉ hủy được vé trước giờ chiếu ít nhất " + props.cancelCutoffMinutes() + " phút");
        }
        close(booking, BookingStatus.CANCELLED, reason == null || reason.isBlank() ? "Khách hủy vé" : reason.trim());
        booking.setCancelledAt(now);
        booking.setRefundStatus(RefundStatus.PENDING);
        booking.setRefundReason("Khách hủy vé trước giờ chiếu");
        log.info("Booking {} khách hủy vé đã thanh toán, chờ hoàn tiền txnRef={}", booking.getId(), booking.getPaymentTxnRef());
        return BookingResponse.from(bookingRepository.saveAndFlush(booking), now, props.cancelCutoffMinutes());
    }

    @Transactional
    public PaymentApplyResult applyPaymentSuccess(String bookingId, String txnRef, String transactionNo, String source) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("đơn đặt vé", bookingId));
        LocalDateTime now = LocalDateTime.now(clock);
        boolean sameTxn = txnRef != null && txnRef.equals(booking.getPaymentTxnRef());
        if (booking.getPaidAt() != null) {
            if (sameTxn || booking.getPaymentTxnRef() == null) {
                return new PaymentApplyResult(booking.getStatus() == BookingStatus.PAID
                        ? PaymentOutcome.ALREADY_CONFIRMED : PaymentOutcome.IGNORED, booking, null);
            }
            return needsRefund(booking, txnRef, "Đơn đã được thanh toán bằng giao dịch khác");
        }
        if (RefundStatus.PENDING.equals(booking.getRefundStatus()) && sameTxn) {
            return new PaymentApplyResult(PaymentOutcome.IGNORED, booking, null);
        }
        if (booking.getStartTime() != null && !booking.getStartTime().isAfter(now)) {
            if (booking.getStatus().holdsSeats()) close(booking, BookingStatus.EXPIRED, "Suất chiếu đã bắt đầu");
            return needsRefund(booking, txnRef, "Tiền về sau khi suất chiếu đã bắt đầu");
        }
        if (booking.getStatus().holdsSeats()) {
            markPaid(booking, txnRef, transactionNo, source, now);
            return new PaymentApplyResult(PaymentOutcome.CONFIRMED, booking, null);
        }
        if (booking.getStatus() == BookingStatus.EXPIRED) {
            String takenBy = seatsTakenBy(booking);
            if (takenBy != null) {
                return needsRefund(booking, txnRef, "Hết giờ giữ ghế, ghế " + takenBy + " đã có người khác đặt");
            }
            booking.getSeats().forEach(seat -> seat.setActiveKey(BookingSeat.activeKey(booking.getShowtimeId(), seat.getSeatId())));
            markPaid(booking, txnRef, transactionNo, source, now);
            log.info("Booking {} đã hết giờ giữ ghế nhưng ghế còn trống, nhận lại ghế sau khi VNPay báo đã trả txnRef={}", bookingId, txnRef);
            return new PaymentApplyResult(PaymentOutcome.CONFIRMED, booking, null);
        }
        return needsRefund(booking, txnRef, "Đơn đã bị hủy trước khi tiền về");
    }

    @Transactional
    public Booking manualConfirm(String bookingId, String txnRef, String actor) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("đơn đặt vé", bookingId));
        if (booking.getStatus() == BookingStatus.PAID) return booking;
        LocalDateTime now = LocalDateTime.now(clock);
        if (booking.getStartTime() != null && !booking.getStartTime().isAfter(now)) {
            throw new BadRequestException("Suất chiếu đã bắt đầu, không xác nhận vé được nữa");
        }
        if (!booking.getStatus().holdsSeats()) {
            String takenBy = seatsTakenBy(booking);
            if (takenBy != null) throw new ConflictException("Ghế " + takenBy + " đã có người khác đặt, chỉ có thể hoàn tiền");
            booking.getSeats().forEach(seat -> seat.setActiveKey(BookingSeat.activeKey(booking.getShowtimeId(), seat.getSeatId())));
        }
        booking.setRefundStatus(null);
        booking.setRefundReason(null);
        booking.setCancelledAt(null);
        markPaid(booking, txnRef, null, "MANUAL:" + actor, now);
        log.info("Booking {} được {} xác nhận vé thủ công txnRef={}", bookingId, actor, txnRef);
        return bookingRepository.saveAndFlush(booking);
    }

    @Transactional
    public Booking applyPaymentFailure(String bookingId, String txnRef, String reason) {
        Booking booking = bookingRepository.findById(bookingId).orElse(null);
        if (booking == null) return null;
        boolean sameTxn = booking.getPaymentTxnRef() == null || booking.getPaymentTxnRef().equals(txnRef);
        if (booking.getStatus().holdsSeats() && sameTxn) {
            close(booking, BookingStatus.CANCELLED, "Thanh toán không thành công" + (reason == null ? "" : ": " + reason));
            log.info("Booking {} hủy do thanh toán thất bại txnRef={}, đã nhả ghế", bookingId, txnRef);
        }
        return booking;
    }

    @Transactional
    public Booking applyRefunded(String bookingId, String txnRef) {
        Booking booking = bookingRepository.findById(bookingId).orElse(null);
        if (booking == null) return null;
        booking.setRefundStatus(RefundStatus.DONE);
        booking.setRefundedAt(LocalDateTime.now(clock));
        if (booking.getStatus().holdsSeats()) close(booking, BookingStatus.CANCELLED, "Đã hoàn tiền");
        log.info("Booking {} đã được hoàn tiền txnRef={}", bookingId, txnRef);
        return booking;
    }

    @Transactional(readOnly = true)
    public Booking find(String bookingId) {
        return bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("đơn đặt vé", bookingId));
    }

    private PaymentApplyResult needsRefund(Booking booking, String txnRef, String reason) {
        booking.setRefundStatus(RefundStatus.PENDING);
        booking.setRefundReason(reason);
        log.warn("Booking {} khách đã trả tiền nhưng không giữ được ghế ({}), yêu cầu hoàn tiền txnRef={}", booking.getId(), reason, txnRef);
        return new PaymentApplyResult(PaymentOutcome.NEEDS_REFUND, booking, reason);
    }

    private String seatsTakenBy(Booking booking) {
        List<String> keys = booking.seatIds().stream().map(id -> BookingSeat.activeKey(booking.getShowtimeId(), id)).toList();
        return bookingRepository.findActiveSeats(keys).stream()
                .filter(seat -> !seat.getBooking().getId().equals(booking.getId()))
                .map(BookingSeat::getSeatLabel)
                .findFirst().orElse(null);
    }

    private void markPaid(Booking booking, String txnRef, String transactionNo, String source, LocalDateTime now) {
        booking.setStatus(BookingStatus.PAID);
        booking.setPaidAt(now);
        booking.setPaymentTxnRef(txnRef);
        booking.setPaymentRef(transactionNo == null || transactionNo.isBlank() ? txnRef
                : transactionNo.chars().allMatch(Character::isDigit) ? "VNPAY-" + transactionNo : transactionNo);
        booking.setConfirmSource(source);
        booking.setExpiresAt(null);
        booking.setCancelReason(null);
        seatLockService.release(booking.getShowtimeId(), booking.seatIds(), booking.getId());
    }

    public enum PaymentOutcome { CONFIRMED, ALREADY_CONFIRMED, NEEDS_REFUND, IGNORED }

    public record PaymentApplyResult(PaymentOutcome outcome, Booking booking, String reason) {
    }

    @Transactional
    public int expireOverdue() {
        List<Booking> overdue = bookingRepository.findByStatusInAndExpiresAtBefore(
                List.of(BookingStatus.PENDING, BookingStatus.PAYING), LocalDateTime.now(clock));
        overdue.forEach(this::expireIfOverdue);
        return overdue.size();
    }

    long priceOf(ShowtimeInfo showtime, String seatType) {
        return priceOf(showtime, seatType, TicketType.defaultFor(seatType));
    }

    long priceOf(ShowtimeInfo showtime, String seatType, TicketType type) {
        long base = showtime.basePrice() == null ? 0 : showtime.basePrice();
        if ("COUPLE".equalsIgnoreCase(seatType)) return base * 2 + props.coupleSurcharge();
        long price = "VIP".equalsIgnoreCase(seatType) ? base + props.vipSurcharge() : base;
        long discount = switch (type) {
            case STUDENT -> props.studentDiscount();
            case SENIOR -> props.seniorDiscount();
            default -> 0;
        };
        return Math.max(0, price - discount);
    }

    private List<TicketType> assignTicketTypes(List<SeatMapInfo.Seat> chosen, Map<TicketType, Integer> tickets) {
        if (tickets == null || tickets.isEmpty()) {
            return chosen.stream().map(s -> TicketType.defaultFor(s.seatType())).toList();
        }
        long coupleSeats = chosen.stream().filter(s -> "COUPLE".equalsIgnoreCase(s.seatType())).count();
        long singleSeats = chosen.size() - coupleSeats;
        Deque<TicketType> singles = new ArrayDeque<>();
        int coupleTickets = 0;
        for (TicketType type : TicketType.values()) {
            Integer value = tickets.get(type);
            int count = value == null ? 0 : value;
            if (count < 0) throw new BadRequestException("Số lượng vé không hợp lệ");
            if (type.couple()) coupleTickets += count;
            else for (int i = 0; i < count; i++) singles.add(type);
        }
        if (coupleTickets != coupleSeats) {
            throw new BadRequestException("Số vé đôi (" + coupleTickets + ") không khớp số ghế đôi đã chọn (" + coupleSeats + ")");
        }
        if (singles.size() != singleSeats) {
            throw new BadRequestException("Số vé đơn (" + singles.size() + ") không khớp số ghế đơn đã chọn (" + singleSeats + ")");
        }
        List<TicketType> result = new ArrayList<>();
        for (SeatMapInfo.Seat seat : chosen) {
            result.add("COUPLE".equalsIgnoreCase(seat.seatType()) ? TicketType.COUPLE : singles.poll());
        }
        return result;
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

    private boolean isOverdue(Booking booking, LocalDateTime now) {
        return booking.getExpiresAt() != null && !booking.getExpiresAt().isAfter(now);
    }

    private void expireIfOverdue(Booking booking) {
        if (booking.getStatus().holdsSeats() && isOverdue(booking, LocalDateTime.now(clock))) {
            close(booking, BookingStatus.EXPIRED,
                    booking.getStatus() == BookingStatus.PAYING ? "Hết thời gian thanh toán" : "Hết thời gian giữ ghế");
        }
    }

    private void close(Booking booking, BookingStatus status, String reason) {
        booking.setStatus(status);
        booking.setCancelReason(reason);
        booking.setExpiresAt(null);
        booking.getSeats().forEach(seat -> seat.setActiveKey(null));
        seatLockService.release(booking.getShowtimeId(), booking.seatIds(), booking.getId());
    }
}
