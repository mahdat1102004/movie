package com.movie.booking_service.lock;

import java.time.Duration;
import java.util.Collection;
import java.util.Map;

public interface SeatLockService {

    boolean lock(String showtimeId, String seatId, String bookingId, Duration ttl);

    void release(String showtimeId, Collection<String> seatIds, String bookingId);

    Map<String, String> holders(String showtimeId, Collection<String> seatIds);
}
