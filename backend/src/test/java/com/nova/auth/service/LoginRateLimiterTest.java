package com.nova.auth.service;

import com.nova.config.RedisRateLimitCounter;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class LoginRateLimiterTest {
    @Test
    void localFallbackStillBlocksAfterRepeatedFailuresWhenRedisIsUnavailable() {
        RedisRateLimitCounter redis = mock(RedisRateLimitCounter.class);
        when(redis.count(org.mockito.ArgumentMatchers.anyString())).thenReturn(null);
        when(redis.increment(org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.any()))
                .thenReturn(null);
        LoginRateLimiter limiter = new LoginRateLimiter(redis);

        for (int attempt = 0; attempt < 5; attempt++) {
            limiter.failed("Customer@Example.test", "192.0.2.12");
        }

        ResponseStatusException blocked = assertThrows(ResponseStatusException.class,
                () -> limiter.check("customer@example.test", "192.0.2.12"));
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, blocked.getStatusCode());

        limiter.succeeded("customer@example.test", "192.0.2.12");
        assertDoesNotThrow(() -> limiter.check("customer@example.test", "192.0.2.12"));
    }
}
