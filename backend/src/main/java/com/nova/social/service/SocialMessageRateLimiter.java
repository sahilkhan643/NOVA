package com.nova.social.service;

import com.nova.config.RedisRateLimitCounter;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class SocialMessageRateLimiter {
    private static final Duration WINDOW = Duration.ofMinutes(5);
    private static final int LIMIT = 20;
    private final ConcurrentHashMap<Long, Window> windows = new ConcurrentHashMap<>();
    private final AtomicInteger operations = new AtomicInteger();
    private final RedisRateLimitCounter redis;

    public SocialMessageRateLimiter(RedisRateLimitCounter redis) {
        this.redis = redis;
    }

    public void consume(Long userId) {
        Instant now = Instant.now();
        String key = "social-message:" + userId;
        Long sharedCount = redis.count(key);
        if (sharedCount != null) {
            if (sharedCount >= LIMIT) {
                throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                        "You have sent too many group messages. Try again later.");
            }
            if (redis.increment(key, WINDOW) != null) return;
        }
        windows.compute(userId, (unused, previous) -> {
            Window current = previous == null || previous.startedAt().plus(WINDOW).isBefore(now)
                    ? new Window(0, now) : previous;
            if (current.count() >= LIMIT) {
                throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                        "You have sent too many group messages. Try again later.");
            }
            return new Window(current.count() + 1, current.startedAt());
        });
        if ((operations.incrementAndGet() & 255) == 0) {
            windows.entrySet().removeIf(entry -> entry.getValue().startedAt().plus(WINDOW.multipliedBy(4)).isBefore(now));
        }
    }

    private record Window(int count, Instant startedAt) {}
}
