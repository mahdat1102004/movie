package com.movie.booking_service.service;

import com.movie.booking_service.dto.AdminAnalyticsResponse;
import com.movie.booking_service.dto.AdminBookingResponse;
import com.movie.booking_service.dto.AdminBreakdownResponse;
import com.movie.booking_service.dto.AdminStatsResponse;
import com.movie.booking_service.dto.PageResponse;
import com.movie.booking_service.entity.Booking;
import com.movie.booking_service.entity.BookingSeat;
import com.movie.booking_service.entity.BookingStatus;
import com.movie.booking_service.entity.TicketType;
import com.movie.booking_service.exception.BadRequestException;
import com.movie.booking_service.repository.BookingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AdminBookingService {
    private static final int MAX_RANGE_DAYS = 366;

    private final BookingRepository bookingRepository;
    private final Clock clock;

    @Transactional(readOnly = true)
    public AdminStatsResponse stats(LocalDate from, LocalDate to) {
        LocalDate end = to != null ? to : LocalDate.now(clock);
        LocalDate start = from != null ? from : end.minusDays(29);
        if (end.isBefore(start)) throw new BadRequestException("Ngày kết thúc phải sau ngày bắt đầu");
        long days = ChronoUnit.DAYS.between(start, end) + 1;
        if (days > MAX_RANGE_DAYS) throw new BadRequestException("Chỉ thống kê tối đa " + MAX_RANGE_DAYS + " ngày");

        List<Booking> bookings = load(start, end);
        List<Booking> paid = bookings.stream().filter(b -> b.getStatus() == BookingStatus.PAID).toList();
        Map<BookingStatus, Long> byStatus = bookings.stream()
                .collect(Collectors.groupingBy(Booking::getStatus, Collectors.counting()));
        long previousRevenue = bookingRepository.sumTotalPriceByStatusAndCreatedAtBetween(BookingStatus.PAID,
                start.minusDays(days).atStartOfDay(), start.atStartOfDay());

        return new AdminStatsResponse(start, end,
                paid.stream().mapToLong(Booking::getTotalPrice).sum(),
                paid.stream().mapToLong(b -> b.getSeats().size()).sum(),
                byStatus.getOrDefault(BookingStatus.PAID, 0L),
                byStatus.getOrDefault(BookingStatus.PENDING, 0L) + byStatus.getOrDefault(BookingStatus.PAYING, 0L),
                byStatus.getOrDefault(BookingStatus.CANCELLED, 0L),
                byStatus.getOrDefault(BookingStatus.EXPIRED, 0L),
                paid.stream().map(Booking::getUserId).distinct().count(),
                previousRevenue,
                revenueByDay(paid, start, end),
                topMovies(paid),
                byName(paid, Booking::getCinemaName),
                bySeatType(paid));
    }

    @Transactional(readOnly = true)
    public AdminAnalyticsResponse analytics(LocalDate from, LocalDate to) {
        LocalDate end = to != null ? to : LocalDate.now(clock);
        LocalDate start = from != null ? from : end.minusDays(89);
        if (end.isBefore(start)) throw new BadRequestException("Ngày kết thúc phải sau ngày bắt đầu");
        if (ChronoUnit.DAYS.between(start, end) + 1 > MAX_RANGE_DAYS) {
            throw new BadRequestException("Chỉ phân tích tối đa " + MAX_RANGE_DAYS + " ngày");
        }
        LocalDateTime since = start.atStartOfDay();
        LocalDateTime until = end.plusDays(1).atStartOfDay();

        List<AdminAnalyticsResponse.ShowtimeSales> showtimes = bookingRepository
                .sumByShowtime(BookingStatus.PAID, since, until).stream()
                .map(r -> new AdminAnalyticsResponse.ShowtimeSales((String) r[0], (String) r[1], (String) r[2],
                        (String) r[3], (LocalDateTime) r[4], ((Number) r[6]).longValue(),
                        ((Number) r[7]).longValue(), ((Number) r[5]).longValue()))
                .sorted(Comparator.comparing(AdminAnalyticsResponse.ShowtimeSales::startTime))
                .toList();

        Map<TicketType, long[]> byType = new EnumMap<>(TicketType.class);
        bookingRepository.sumByTicketType(BookingStatus.PAID, since, until).forEach(r -> {
            TicketType type = r[0] != null ? (TicketType) r[0] : TicketType.defaultFor((String) r[1]);
            long[] acc = byType.computeIfAbsent(type, t -> new long[2]);
            acc[0] += ((Number) r[2]).longValue();
            acc[1] += ((Number) r[3]).longValue();
        });
        List<AdminAnalyticsResponse.TicketMix> mix = Arrays.stream(TicketType.values())
                .map(t -> new AdminAnalyticsResponse.TicketMix(t.name(), t.label(),
                        byType.getOrDefault(t, new long[2])[0], byType.getOrDefault(t, new long[2])[1]))
                .toList();

        List<Long> perUser = bookingRepository.countPerUser(BookingStatus.PAID, since, until);
        long bookings = perUser.stream().mapToLong(Long::longValue).sum();
        long tickets = showtimes.stream().mapToLong(AdminAnalyticsResponse.ShowtimeSales::tickets).sum();
        long revenue = showtimes.stream().mapToLong(AdminAnalyticsResponse.ShowtimeSales::revenue).sum();
        var customers = new AdminAnalyticsResponse.Customers(perUser.size(),
                perUser.stream().filter(n -> n >= 2).count(), bookings,
                bookings == 0 ? 0 : (double) tickets / bookings,
                bookings == 0 ? 0 : revenue / bookings);

        return new AdminAnalyticsResponse(start, end, showtimes, mix, customers);
    }

    @Transactional(readOnly = true)
    public AdminBreakdownResponse breakdown(LocalDate from, LocalDate to) {
        LocalDate end = to != null ? to : LocalDate.now(clock);
        LocalDate start = from != null ? from : end.minusDays(179);
        if (end.isBefore(start)) throw new BadRequestException("Ngày kết thúc phải sau ngày bắt đầu");
        if (ChronoUnit.DAYS.between(start, end) + 1 > MAX_RANGE_DAYS) {
            throw new BadRequestException("Chỉ phân tích tối đa " + MAX_RANGE_DAYS + " ngày");
        }
        List<AdminBreakdownResponse.Row> rows = bookingRepository.sumByMonthMovieCinema(BookingStatus.PAID,
                        start.atStartOfDay(), end.plusDays(1).atStartOfDay())
                .stream()
                .map(r -> new AdminBreakdownResponse.Row(
                        YearMonth.of(((Number) r[0]).intValue(), ((Number) r[1]).intValue()).toString(),
                        (String) r[2], (String) r[3], (String) r[4],
                        ((Number) r[6]).longValue(), ((Number) r[7]).longValue(), ((Number) r[5]).longValue()))
                .sorted(Comparator.comparing(AdminBreakdownResponse.Row::month)
                        .thenComparing(AdminBreakdownResponse.Row::movieTitle)
                        .thenComparing(AdminBreakdownResponse.Row::cinemaName))
                .toList();
        return new AdminBreakdownResponse(start, end, rows);
    }

    @Transactional(readOnly = true)
    public PageResponse<AdminBookingResponse> bookings(BookingStatus status, String keyword, int page, int size) {
        var pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
                Sort.by(Sort.Direction.DESC, "createdAt"));
        String kw = StringUtils.hasText(keyword) ? keyword.trim() : null;
        return PageResponse.of(bookingRepository.adminSearch(status, kw, pageable), AdminBookingResponse::from);
    }

    private List<Booking> load(LocalDate start, LocalDate end) {
        return bookingRepository.findWithSeatsByCreatedAtBetween(start.atStartOfDay(), end.plusDays(1).atStartOfDay());
    }

    private List<AdminStatsResponse.DayPoint> revenueByDay(List<Booking> paid, LocalDate start, LocalDate end) {
        Map<LocalDate, List<Booking>> byDay = paid.stream()
                .collect(Collectors.groupingBy(b -> b.getCreatedAt().toLocalDate()));
        List<AdminStatsResponse.DayPoint> points = new ArrayList<>();
        for (LocalDate d = start; !d.isAfter(end); d = d.plusDays(1)) {
            List<Booking> list = byDay.getOrDefault(d, List.of());
            points.add(new AdminStatsResponse.DayPoint(d,
                    list.stream().mapToLong(Booking::getTotalPrice).sum(),
                    list.stream().mapToLong(b -> b.getSeats().size()).sum()));
        }
        return points;
    }

    private List<AdminStatsResponse.MovieStat> topMovies(List<Booking> paid) {
        return paid.stream()
                .collect(Collectors.groupingBy(b -> Objects.requireNonNullElse(b.getMovieId(), "?"),
                        LinkedHashMap::new, Collectors.toList()))
                .values().stream()
                .map(list -> {
                    Booking first = list.get(0);
                    return new AdminStatsResponse.MovieStat(first.getMovieId(), first.getMovieTitle(),
                            first.getMoviePosterUrl(),
                            list.stream().mapToLong(b -> b.getSeats().size()).sum(),
                            list.stream().mapToLong(Booking::getTotalPrice).sum(),
                            list.size());
                })
                .sorted(Comparator.comparingLong(AdminStatsResponse.MovieStat::revenue).reversed())
                .limit(10)
                .toList();
    }

    private List<AdminStatsResponse.NamedStat> byName(List<Booking> paid,
                                                      Function<Booking, String> key) {
        return paid.stream()
                .collect(Collectors.groupingBy(b -> Objects.requireNonNullElse(key.apply(b), "Khác")))
                .entrySet().stream()
                .map(e -> new AdminStatsResponse.NamedStat(e.getKey(),
                        e.getValue().stream().mapToLong(b -> b.getSeats().size()).sum(),
                        e.getValue().stream().mapToLong(Booking::getTotalPrice).sum()))
                .sorted(Comparator.comparingLong(AdminStatsResponse.NamedStat::revenue).reversed())
                .toList();
    }

    private List<AdminStatsResponse.NamedStat> bySeatType(List<Booking> paid) {
        return paid.stream()
                .flatMap(b -> b.getSeats().stream())
                .collect(Collectors.groupingBy(BookingSeat::getSeatType))
                .entrySet().stream()
                .map(e -> new AdminStatsResponse.NamedStat(e.getKey(), e.getValue().size(),
                        e.getValue().stream().mapToLong(BookingSeat::getPrice).sum()))
                .sorted(Comparator.comparingLong(AdminStatsResponse.NamedStat::tickets).reversed())
                .toList();
    }
}
