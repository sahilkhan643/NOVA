package com.nova.config;

import com.nova.auth.service.LoginRateLimiter;
import java.time.Duration;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.UUID;
import java.util.HexFormat;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.data.redis.connection.RedisPassword;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.connection.lettuce.LettuceClientConfiguration;
import org.springframework.data.redis.serializer.JdkSerializationRedisSerializer;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

@EnabledIfEnvironmentVariable(named = "NOVA_UPSTASH_TEST_ENABLED", matches = "true")
class UpstashRedisConnectionTest {
    @Test
    void verifiesTlsLifecycleCachingAndRateLimitControls() throws Exception {
        RedisStandaloneConfiguration server = new RedisStandaloneConfiguration(required("REDIS_HOST"),
                Integer.parseInt(required("REDIS_PORT")));
        server.setUsername(required("REDIS_USERNAME"));
        server.setPassword(RedisPassword.of(required("REDIS_PASSWORD")));
        LettuceClientConfiguration client = LettuceClientConfiguration.builder()
                .commandTimeout(Duration.ofSeconds(5)).useSsl().build();
        LettuceConnectionFactory factory = new LettuceConnectionFactory(server, client);
        factory.afterPropertiesSet();
        StringRedisTemplate redis = new StringRedisTemplate(factory);
        redis.afterPropertiesSet();

        String key = "nova:integration-test:" + UUID.randomUUID();
        String expiringKey = key + ":expires";
        String email = "redis-check-" + UUID.randomUUID() + "@example.test";
        String ip = randomDocumentationAddress();
        String emailActionIp = randomDocumentationAddress();
        try {
            try (var connection = redis.getConnectionFactory().getConnection()) {
                assertEquals("PONG", connection.ping());
            }
            redis.opsForValue().set(key, "stored", Duration.ofSeconds(30));
            assertEquals("stored", redis.opsForValue().get(key));
            assertNotNull(redis.getExpire(key, TimeUnit.SECONDS));

            redis.opsForValue().set(expiringKey, "short-lived", Duration.ofSeconds(2));
            assertEquals("short-lived", redis.opsForValue().get(expiringKey));
            assertEquals("short-lived", redis.opsForValue().get(expiringKey));
            Thread.sleep(2200);
            assertNull(redis.opsForValue().get(expiringKey));

            CacheManager cacheManager = new CacheConfig().redisCacheManager(factory);
            Cache catalog = cacheManager.getCache("catalog-products");
            assertNotNull(catalog);
            catalog.put(key, "cached-catalogue");
            Cache.ValueWrapper cached = null;
            for (int attempt = 0; attempt < 6 && cached == null; attempt++) {
                cached = catalog.get(key);
                if (cached == null) Thread.sleep(100);
            }
            byte[] cacheKey = ("nova:cache:v1:catalog-products:" + key).getBytes(StandardCharsets.UTF_8);
            byte[] rawValue;
            try (var connection = redis.getConnectionFactory().getConnection()) {
                rawValue = connection.stringCommands().get(cacheKey);
            }
            String rawValueInfo = rawValue == null ? "missing" : "bytes=" + rawValue.length;
            if (rawValue != null) {
                try {
                    Object decoded = new JdkSerializationRedisSerializer().deserialize(rawValue);
                    rawValueInfo += ",jdkDecoded=" + (decoded == null ? "null" : decoded.getClass().getSimpleName());
                } catch (RuntimeException error) {
                    rawValueInfo += ",jdkDecodeError=" + error.getClass().getSimpleName();
                }
            }
            assertNotNull(cached, "Cache round-trip failed (manager=" + cacheManager.getClass().getName()
                    + ", expected Redis key present=" + redis.hasKey("nova:cache:v1:catalog-products:" + key)
                    + ", raw cache value=" + rawValueInfo + ")");
            assertEquals("cached-catalogue", cached.get());
            catalog.evict(key);
            Cache.ValueWrapper afterEviction = null;
            for (int attempt = 0; attempt < 6 && (afterEviction != null || Boolean.TRUE.equals(redis.hasKey("nova:cache:v1:catalog-products:" + key))); attempt++) {
                afterEviction = catalog.get(key);
                if (afterEviction != null || Boolean.TRUE.equals(redis.hasKey("nova:cache:v1:catalog-products:" + key))) Thread.sleep(100);
            }
            assertNull(afterEviction, "Cache value remained after eviction; redisKeyPresent="
                    + redis.hasKey("nova:cache:v1:catalog-products:" + key));

            RedisRateLimitCounter counter = new RedisRateLimitCounter(redis, true);
            LoginRateLimiter limiter = new LoginRateLimiter(counter);
            for (int attempt = 0; attempt < 5; attempt++) {
                limiter.check(email, ip);
                limiter.failed(email, ip);
            }
            ResponseStatusException blocked = assertThrows(ResponseStatusException.class,
                    () -> limiter.check(email, ip));
            assertEquals(429, blocked.getStatusCode().value());
            limiter.succeeded(email, ip);
            assertDoesNotThrow(() -> limiter.check(email, ip));

            for (int attempt = 0; attempt < 10; attempt++) limiter.consumeEmailAction(emailActionIp);
            ResponseStatusException emailActionBlocked = assertThrows(ResponseStatusException.class,
                    () -> limiter.consumeEmailAction(emailActionIp));
            assertEquals(429, emailActionBlocked.getStatusCode().value());
        } finally {
            redis.delete(key);
            redis.delete(expiringKey);
            redis.delete("nova:cache:v1:catalog-products:" + key);
            redis.delete("nova:rate:v1:login:" + digest("account-ip:" + email.strip().toLowerCase(Locale.ROOT) + "|" + ip.strip()));
            redis.delete("nova:rate:v1:login:" + digest("ip:" + ip.strip()));
            redis.delete("nova:rate:v1:email-action:" + digest("email-action-ip:" + emailActionIp.strip()));
            factory.destroy();
        }
    }

    private static String randomDocumentationAddress() {
        String hex = UUID.randomUUID().toString().replace("-", "").substring(0, 24);
        return "2001:db8:" + hex.replaceAll("(.{4})(?!$)", "$1:");
    }

    private static String digest(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new AssertionError("SHA-256 is unavailable", impossible);
        }
    }

    private static String required(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) throw new IllegalStateException(name + " is required for Upstash verification");
        return value;
    }
}
