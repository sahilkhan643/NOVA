package com.nova.ai;

import com.nova.ai.service.AiQuotaInterceptor;
import com.nova.config.RedisRateLimitCounter;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AiQuotaInterceptorTest {
    @Test
    void localLimitsRemainActiveDuringRedisOutageAndRecovery() {
        var redis = mock(RedisRateLimitCounter.class);
        var quota = new AiQuotaInterceptor(redis, 2, 4);
        var request = new MockHttpServletRequest();
        request.setRemoteAddr("192.0.2.1");
        var response = new MockHttpServletResponse();
        assertTrue(quota.preHandle(request, response, null));
        assertTrue(quota.preHandle(request, response, null));
        assertEquals(429, assertThrows(ResponseStatusException.class,
                () -> quota.preHandle(request, response, null)).getStatusCode().value());
        when(redis.increment(anyString(), any())).thenReturn(3L);
        request.setRemoteAddr("192.0.2.2");
        assertEquals(429, assertThrows(ResponseStatusException.class,
                () -> quota.preHandle(request, response, null)).getStatusCode().value());
    }
}
