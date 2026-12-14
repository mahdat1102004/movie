package com.movie.notification_service.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
@RequiredArgsConstructor
public class SentRegistry {

    private static final Duration KEEP = Duration.ofDays(7);

    private final StringRedisTemplate redis;

    public boolean alreadySent(String key) {
        return Boolean.TRUE.equals(redis.hasKey("notif:" + key));
    }

    public void markSent(String key) {
        redis.opsForValue().set("notif:" + key, "1", KEEP);
    }
}
