package com.nova.config;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BoundedLocalCacheTest {
    @Test
    void evictsLeastRecentlyUsedAndExpires() throws Exception {
        var cache = new BoundedLocalCache("test", 2, Duration.ofMillis(100));
        cache.put("a", 1);
        cache.put("b", 2);
        assertEquals(1, cache.get("a", Integer.class));
        cache.put("c", 3);
        assertNull(cache.get("b"));
        Thread.sleep(130);
        assertNull(cache.get("a"));
        assertNull(cache.get("c"));
    }

    @Test
    void failedLoaderIsNotCached() {
        var cache = new BoundedLocalCache("test", 2, Duration.ofSeconds(5));
        assertThrows(org.springframework.cache.Cache.ValueRetrievalException.class,
                () -> cache.get("key", () -> { throw new IllegalStateException(); }));
        assertNull(cache.get("key"));
    }
}
