package com.nova.support;

import java.util.UUID;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

public abstract class IsolatedDatabaseSupport {
    protected static com.nova.catalog.entity.Product publishedFixture(com.nova.catalog.entity.Product product) {
        product.setPriceSourceRecord("Isolated test fixture");
        product.setActive(true);
        return product;
    }
    private static final String TEST_SIGNING_KEY = UUID.randomUUID() + ":" + UUID.randomUUID();

    @DynamicPropertySource
    static void isolatedProperties(DynamicPropertyRegistry properties) {
        String url = System.getenv("DB_URL");
        if (url == null || !url.matches("jdbc:postgresql://(127\\.0\\.0\\.1|localhost):[0-9]+/nova_test")) {
            throw new IllegalStateException("Integration tests require the disposable local nova_test database");
        }
        properties.add("spring.datasource.url", () -> url);
        properties.add("spring.datasource.username", () -> System.getenv("DB_USERNAME"));
        properties.add("spring.datasource.password", () -> System.getenv().getOrDefault("DB_PASSWORD", ""));
        // Flyway can otherwise use a separately configured datasource from a private .env.
        properties.add("spring.flyway.url", () -> url);
        properties.add("spring.flyway.user", () -> System.getenv("DB_USERNAME"));
        properties.add("spring.flyway.password", () -> System.getenv().getOrDefault("DB_PASSWORD", ""));
        properties.add("nova.security.jwt-secret", () -> TEST_SIGNING_KEY);
        properties.add("nova.web.allowed-origin", () -> "http://localhost:4201");
        properties.add("nova.redis.cache-enabled", () -> false);
        properties.add("nova.redis.rate-limits-enabled", () -> false);
    }
}
