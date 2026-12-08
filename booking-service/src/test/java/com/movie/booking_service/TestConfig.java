package com.movie.booking_service;

import com.movie.booking_service.lock.SeatLockService;
import com.movie.booking_service.messaging.BookingEvent;
import com.movie.booking_service.messaging.BookingEventPublisher;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.time.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@TestConfiguration
public class TestConfig {
    public static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    public static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 6, 10, 0);

    @Bean
    @Primary
    public MutableClock testClock() {
        return new MutableClock(NOW.atZone(ZONE).toInstant(), ZONE);
    }

    @Bean
    @Primary
    public InMemorySeatLockService inMemorySeatLockService(MutableClock clock) {
        return new InMemorySeatLockService(clock);
    }

    @Bean
    @Primary
    public RecordingPublisher recordingPublisher() {
        return new RecordingPublisher();
    }

    public static class RecordingPublisher extends BookingEventPublisher {
        public final List<BookingEvent> events = Collections.synchronizedList(new ArrayList<>());

        RecordingPublisher() {
            super(null);
        }

        @Override
        public void publish(BookingEvent event) {
            events.add(event);
        }
    }

    public static class MutableClock extends Clock {
        private Instant instant;
        private final ZoneId zone;

        MutableClock(Instant instant, ZoneId zone) {
            this.instant = instant;
            this.zone = zone;
        }

        public void reset() {
            instant = NOW.atZone(ZONE).toInstant();
        }

        public void advance(Duration d) {
            instant = instant.plus(d);
        }

        @Override
        public ZoneId getZone() {
            return zone;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return new MutableClock(instant, zone);
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }

    public static class InMemorySeatLockService implements SeatLockService {
        private record Hold(String bookingId, Instant until) {
        }

        private final Map<String, Hold> holds = new ConcurrentHashMap<>();
        private final Clock clock;

        InMemorySeatLockService(Clock clock) {
            this.clock = clock;
        }

        public void clear() {
            holds.clear();
            bypass = false;
        }

        private String key(String showtimeId, String seatId) {
            return showtimeId + ":" + seatId;
        }

        private Hold live(String key) {
            Hold h = holds.get(key);
            if (h != null && !h.until().isAfter(clock.instant())) {
                holds.remove(key);
                return null;
            }
            return h;
        }

        public volatile boolean bypass;

        @Override
        public synchronized String lockAll(String showtimeId, List<String> seatIds, String bookingId, Duration ttl) {
            if (bypass) return null;
            for (String seatId : seatIds) {
                Hold h = live(key(showtimeId, seatId));
                if (h != null && !h.bookingId().equals(bookingId)) return seatId;
            }
            for (String seatId : seatIds) {
                holds.put(key(showtimeId, seatId), new Hold(bookingId, clock.instant().plus(ttl)));
            }
            return null;
        }

        @Override
        public synchronized boolean extend(String showtimeId, Collection<String> seatIds, String bookingId, Duration ttl) {
            for (String seatId : seatIds) {
                Hold h = live(key(showtimeId, seatId));
                if (h == null || !h.bookingId().equals(bookingId)) return false;
            }
            for (String seatId : seatIds) {
                holds.put(key(showtimeId, seatId), new Hold(bookingId, clock.instant().plus(ttl)));
            }
            return true;
        }

        public synchronized void drop(String showtimeId, String seatId) {
            holds.remove(key(showtimeId, seatId));
        }

        @Override
        public synchronized void release(String showtimeId, Collection<String> seatIds, String bookingId) {
            for (String seatId : seatIds) {
                String key = key(showtimeId, seatId);
                Hold h = holds.get(key);
                if (h != null && h.bookingId().equals(bookingId)) holds.remove(key);
            }
        }

        @Override
        public Map<String, String> holders(String showtimeId, Collection<String> seatIds) {
            Map<String, String> result = new HashMap<>();
            for (String seatId : seatIds) {
                Hold h = live(key(showtimeId, seatId));
                if (h != null) result.put(seatId, h.bookingId());
            }
            return result;
        }
    }
}
