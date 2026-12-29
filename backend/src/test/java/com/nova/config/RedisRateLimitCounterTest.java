package com.nova.config;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class RedisRateLimitCounterTest {
    @Test
    void disabledRedisReturnsFallbackSignalWithoutTouchingRedis() {
        StringRedisTemplate template = mock(StringRedisTemplate.class);
        RedisRateLimitCounter counter = new RedisRateLimitCounter(template, false);

        assertNull(counter.count("login:test"));
        assertNull(counter.increment("login:test", java.time.Duration.ofMinutes(1)));
        counter.delete("login:test");
        verifyNoInteractions(template);
    }

    @Test
    void readFailureReturnsFallbackSignal() {
        StringRedisTemplate template = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> values = mock(ValueOperations.class);
        when(template.opsForValue()).thenReturn(values);
        when(values.get("nova:rate:v1:login:test"))
                .thenThrow(new DataAccessResourceFailureException("test Redis outage"));
        RedisRateLimitCounter counter = new RedisRateLimitCounter(template, true);

        assertNull(counter.count("login:test"));
    }
}
