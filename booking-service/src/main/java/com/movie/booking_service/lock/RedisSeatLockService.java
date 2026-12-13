package com.movie.booking_service.lock;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.*;

@Service
@RequiredArgsConstructor
public class RedisSeatLockService implements SeatLockService {

    private static final RedisScript<Long> RELEASE_IF_OWNER = new DefaultRedisScript<>(
            "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end",
            Long.class);

    private final StringRedisTemplate redis;

    static String key(String showtimeId, String seatId) {
        return "seat-hold:" + showtimeId + ":" + seatId;
    }

    @Override
    public boolean lock(String showtimeId, String seatId, String bookingId, Duration ttl) {
        return Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(key(showtimeId, seatId), bookingId, ttl));
    }

    @Override
    public void release(String showtimeId, Collection<String> seatIds, String bookingId) {
        for (String seatId : seatIds) {
            redis.execute(RELEASE_IF_OWNER, List.of(key(showtimeId, seatId)), bookingId);
        }
    }

    @Override
    public Map<String, String> holders(String showtimeId, Collection<String> seatIds) {
        if (seatIds.isEmpty()) return Map.of();
        List<String> ids = new ArrayList<>(seatIds);
        List<String> values = redis.opsForValue().multiGet(ids.stream().map(id -> key(showtimeId, id)).toList());
        Map<String, String> result = new HashMap<>();
        for (int i = 0; i < ids.size() && values != null; i++) {
            if (values.get(i) != null) result.put(ids.get(i), values.get(i));
        }
        return result;
    }
}
