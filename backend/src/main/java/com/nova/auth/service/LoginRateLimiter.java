package com.nova.auth.service;

import com.nova.config.RedisRateLimitCounter;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class LoginRateLimiter {
    private static final Duration WINDOW = Duration.ofMinutes(15);
    private static final Duration RETENTION = Duration.ofHours(1);
    private static final int ACCOUNT_IP_LIMIT = 5;
    private static final int IP_LIMIT = 50;
    private static final int EMAIL_ACTION_LIMIT = 10;
    private final ConcurrentHashMap<String, AttemptWindow> windows = new ConcurrentHashMap<>();
    private final AtomicInteger operations = new AtomicInteger();
    private final RedisRateLimitCounter redis;

    public LoginRateLimiter(RedisRateLimitCounter redis) {
        this.redis = redis;
    }

    public void check(String email, String remoteAddress) {
        String accountIp = accountIpKey(email, remoteAddress);
        String ip = ipKey(remoteAddress);
        Long sharedAccountCount = redis.count("login:" + accountIp);
        Long sharedIpCount = redis.count("login:" + ip);
        if (sharedAccountCount != null && sharedIpCount != null) {
            if (sharedAccountCount >= ACCOUNT_IP_LIMIT || sharedIpCount >= IP_LIMIT) {
                throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Too many sign-in attempts. Try again later.");
            }
            return;
        }
        checkKey(accountIp);
        checkKey(ip);
    }

    public void failed(String email, String remoteAddress) {
        Instant now = Instant.now();
        String accountIp = accountIpKey(email, remoteAddress);
        String ip = ipKey(remoteAddress);
        Long sharedAccountCount = redis.increment("login:" + accountIp, WINDOW);
        Long sharedIpCount = redis.increment("login:" + ip, WINDOW);
        if (sharedAccountCount == null || sharedIpCount == null) {
            increment(accountIp, ACCOUNT_IP_LIMIT, now);
            increment(ip, IP_LIMIT, now);
        }
        pruneOccasionally(now);
    }

    public void succeeded(String email, String remoteAddress) {
        String key = accountIpKey(email, remoteAddress);
        redis.delete("login:" + key);
        windows.remove(key);
    }

    public void consumeEmailAction(String remoteAddress) {
        String key = digest("email-action-ip:" + safeIp(remoteAddress));
        Instant now = Instant.now();
        Long sharedCount = redis.count("email-action:" + key);
        if (sharedCount != null) {
            if (sharedCount >= EMAIL_ACTION_LIMIT) {
                throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Too many account email requests. Try again later.");
            }
            if (redis.increment("email-action:" + key, WINDOW) != null) return;
        }
        windows.compute(key, (unused, old) -> {
            if (old != null && old.blockedUntil() != null && old.blockedUntil().isAfter(now)) {
                throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Too many account email requests. Try again later.");
            }
            AttemptWindow current = old == null || old.windowStartedAt().plus(WINDOW).isBefore(now)
                    ? new AttemptWindow(0, now, null) : old;
            int count = current.attempts() + 1;
            Instant blockedUntil = count >= 10 ? now.plus(WINDOW) : current.blockedUntil();
            return new AttemptWindow(count, current.windowStartedAt(), blockedUntil);
        });
        pruneOccasionally(now);
    }

    private void checkKey(String key) {
        AttemptWindow window = windows.get(key);
        if (window != null && window.blockedUntil() != null && window.blockedUntil().isAfter(Instant.now())) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Too many sign-in attempts. Try again later.");
        }
    }

    private void increment(String key, int limit, Instant now) {
        windows.compute(key, (unused, old) -> {
            AttemptWindow current = old == null || old.windowStartedAt().plus(WINDOW).isBefore(now)
                    ? new AttemptWindow(0, now, null) : old;
            int count = current.attempts() + 1;
            Instant blockedUntil = count >= limit ? now.plus(WINDOW) : current.blockedUntil();
            return new AttemptWindow(count, current.windowStartedAt(), blockedUntil);
        });
    }

    private void pruneOccasionally(Instant now) {
        if ((operations.incrementAndGet() & 1023) != 0) return;
        windows.entrySet().removeIf(entry -> entry.getValue().windowStartedAt().plus(RETENTION).isBefore(now)
                && (entry.getValue().blockedUntil() == null || entry.getValue().blockedUntil().isBefore(now)));
    }

    private String accountIpKey(String email, String remoteAddress) {
        return digest("account-ip:" + (email == null ? "" : email.strip().toLowerCase(Locale.ROOT)) + "|" + safeIp(remoteAddress));
    }

    private String ipKey(String remoteAddress) {
        return digest("ip:" + safeIp(remoteAddress));
    }

    private String safeIp(String remoteAddress) {
        return remoteAddress == null || remoteAddress.isBlank() ? "unknown" : remoteAddress.strip();
    }

    private String digest(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is unavailable", impossible);
        }
    }

    private record AttemptWindow(int attempts, Instant windowStartedAt, Instant blockedUntil) {}
}
