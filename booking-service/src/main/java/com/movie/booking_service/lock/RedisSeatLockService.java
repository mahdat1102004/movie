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

    private static final RedisScript<Long> LOCK_ALL = new DefaultRedisScript<>("""
            for i, key in ipairs(KEYS) do
              local owner = redis.call('get', key)
              if owner and owner ~= ARGV[1] then return i end
            end
            for _, key in ipairs(KEYS) do
              redis.call('set', key, ARGV[1], 'PX', ARGV[2])
            end
            return 0
            """, Long.class);

    private static final RedisScript<Long> EXTEND_IF_OWNER = new DefaultRedisScript<>("""
            for _, key in ipairs(KEYS) do
              if redis.call('get', key) ~= ARGV[1] then return 0 end
            end
            for _, key in ipairs(KEYS) do
              redis.call('pexpire', key, ARGV[2])
            end
            return 1
            """, Long.class);

    private static final RedisScript<Long> RELEASE_IF_OWNER = new DefaultRedisScript<>("""
            local n = 0
            for _, key in ipairs(KEYS) do
              if redis.call('get', key) == ARGV[1] then n = n + redis.call('del', key) end
            end
            return n
            """, Long.class);

    private final StringRedisTemplate redis;

    static String key(String showtimeId, String seatId) {
        return "seat-hold:" + showtimeId + ":" + seatId;
    }

    private static List<String> keys(String showtimeId, Collection<String> seatIds) {
        return seatIds.stream().map(id -> key(showtimeId, id)).toList();
    }

    @Override
    public String lockAll(String showtimeId, List<String> seatIds, String bookingId, Duration ttl) {
        if (seatIds.isEmpty()) return null;
        Long result = redis.execute(LOCK_ALL, keys(showtimeId, seatIds), bookingId, String.valueOf(ttl.toMillis()));
        if (result == null) return seatIds.get(0);
        return result == 0 ? null : seatIds.get(result.intValue() - 1);
    }

    @Override
    public boolean extend(String showtimeId, Collection<String> seatIds, String bookingId, Duration ttl) {
        if (seatIds.isEmpty()) return false;
        Long result = redis.execute(EXTEND_IF_OWNER, keys(showtimeId, seatIds), bookingId, String.valueOf(ttl.toMillis()));
        return result != null && result == 1;
    }

    @Override
    public void release(String showtimeId, Collection<String> seatIds, String bookingId) {
        if (seatIds.isEmpty()) return;
        redis.execute(RELEASE_IF_OWNER, keys(showtimeId, seatIds), bookingId);
    }

    @Override
    public Map<String, String> holders(String showtimeId, Collection<String> seatIds) {
        if (seatIds.isEmpty()) return Map.of();
        List<String> ids = new ArrayList<>(seatIds);
        List<String> values = redis.opsForValue().multiGet(keys(showtimeId, ids));
        Map<String, String> result = new HashMap<>();
        for (int i = 0; i < ids.size() && values != null; i++) {
            if (values.get(i) != null) result.put(ids.get(i), values.get(i));
        }
        return result;
    }
}
