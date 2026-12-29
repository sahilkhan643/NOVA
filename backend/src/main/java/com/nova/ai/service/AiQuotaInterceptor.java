package com.nova.ai.service;

import com.nova.config.RedisRateLimitCounter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerInterceptor;

/** Local limits always apply, including while Redis is unavailable or recovering. */
@Component
public class AiQuotaInterceptor implements HandlerInterceptor {
    private final RedisRateLimitCounter redis;
    private final int perClient;
    private final int global;
    private final Map<String, Integer> clients = new HashMap<>();
    private long window = -1;
    private int total;

    public AiQuotaInterceptor(RedisRateLimitCounter redis,
            @Value("${nova.ai.requests-per-minute:20}") int perClient,
            @Value("${nova.ai.global-requests-per-minute:120}") int global) {
        this.redis = redis;
        this.perClient = Math.max(1, Math.min(1000, perClient));
        this.global = Math.max(1, Math.min(10000, global));
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        long current = System.currentTimeMillis() / 60000;
        String client = hash(request.getRemoteAddr());
        synchronized (this) {
            if (window != current) {
                window = current;
                total = 0;
                clients.clear();
            }
            if (total >= global || clients.getOrDefault(client, 0) >= perClient
                    || (!clients.containsKey(client) && clients.size() >= 4096)) reject();
            total++;
            clients.merge(client, 1, Integer::sum);
        }
        Long all = redis.increment("ai:global:" + current, Duration.ofMinutes(2));
        Long individual = redis.increment("ai:client:" + current + ":" + client, Duration.ofMinutes(2));
        if ((all != null && all > global) || (individual != null && individual > perClient)) reject();
        return true;
    }

    private void reject() {
        throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "AI request limit reached. Try again later.");
    }

    private String hash(String address) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(address.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 unavailable", impossible);
        }
    }
}
