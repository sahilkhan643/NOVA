package com.nova.config;

import java.time.Duration;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

/** Redis-backed fixed-window counters; a null result tells callers to use local fallback. */
@Component
public class RedisRateLimitCounter {
    private static final DefaultRedisScript<Long> INCREMENT_WITH_TTL = new DefaultRedisScript<>(
            "local n=redis.call('INCR',KEYS[1]); if n==1 then redis.call('EXPIRE',KEYS[1],ARGV[1]); end; return n",
            Long.class);

    private final StringRedisTemplate redis;
    private final boolean enabled;

    public RedisRateLimitCounter(StringRedisTemplate redis,
                                 @Value("${nova.redis.rate-limits-enabled:false}") boolean enabled) {
        this.redis = redis;
        this.enabled = enabled;
    }

    public Long count(String key) {
        if (!enabled) return null;
        try {
            String value = redis.opsForValue().get(namespace(key));
            return value == null ? 0L : Long.parseLong(value);
        } catch (DataAccessException | NumberFormatException unavailable) {
            return null;
        }
    }

    public Long increment(String key, Duration ttl) {
        if (!enabled) return null;
        try {
            return redis.execute(INCREMENT_WITH_TTL, List.of(namespace(key)), Long.toString(Math.max(1, ttl.toSeconds())));
        } catch (DataAccessException unavailable) {
            return null;
        }
    }

    public void delete(String key) {
        if (!enabled) return;
        try {
            redis.delete(namespace(key));
        } catch (DataAccessException ignored) {
            // Rate limiters retain their per-process fallback when Redis is unavailable.
        }
    }

    private String namespace(String key) {
        return "nova:rate:v1:" + key;
    }
}
