package com.movie.booking_service.lock;

import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.Map;

public interface SeatLockService {

    String lockAll(String showtimeId, List<String> seatIds, String bookingId, Duration ttl);

    boolean extend(String showtimeId, Collection<String> seatIds, String bookingId, Duration ttl);

    void release(String showtimeId, Collection<String> seatIds, String bookingId);

    Map<String, String> holders(String showtimeId, Collection<String> seatIds);
}
