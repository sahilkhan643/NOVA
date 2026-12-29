package com.nova.config;

import java.time.Duration;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Map;
import java.util.HexFormat;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.support.SimpleCacheManager;
import org.springframework.cache.annotation.CachingConfigurer;
import org.springframework.beans.factory.annotation.Value;
import java.util.List;
import org.springframework.cache.interceptor.CacheErrorHandler;
import org.springframework.cache.interceptor.KeyGenerator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;

@Configuration
@EnableCaching
public class CacheConfig implements CachingConfigurer {
    private static final Logger log = LoggerFactory.getLogger(CacheConfig.class);
    private static final String PRODUCTS = "catalog-products";
    private static final String PRODUCT = "catalog-product";
    private static final String CATEGORIES = "catalog-categories";
    private static final String BRANDS = "catalog-brands";
    private static final String SEARCH_SUGGESTIONS = "search-suggestions";
    private static final String STOREFRONT_HOMEPAGE = "storefront-homepage";
    private static final String BEAUTY_PAGE = "beauty-page";
    private static final String CATEGORY_TREE = "catalog-category-tree";
    private static final String ADMIN_DASHBOARD = "admin-dashboard";

    @Bean
    @ConditionalOnProperty(prefix = "nova.redis", name = "cache-enabled", havingValue = "true")
    CacheManager redisCacheManager(RedisConnectionFactory connectionFactory) {
        RedisCacheConfiguration defaults = RedisCacheConfiguration.defaultCacheConfig()
                .disableCachingNullValues()
                .computePrefixWith(name -> "nova:cache:v1:" + name + ":")
                .entryTtl(Duration.ofSeconds(30));
        Map<String, RedisCacheConfiguration> cachePolicies = Map.of(
                PRODUCTS, defaults.entryTtl(Duration.ofSeconds(30)),
                PRODUCT, defaults.entryTtl(Duration.ofSeconds(30)),
                CATEGORIES, defaults.entryTtl(Duration.ofMinutes(10)),
                CATEGORY_TREE, defaults.entryTtl(Duration.ofMinutes(10)),
                BRANDS, defaults.entryTtl(Duration.ofMinutes(10)),
                SEARCH_SUGGESTIONS, defaults.entryTtl(Duration.ofSeconds(30)),
                STOREFRONT_HOMEPAGE, defaults.entryTtl(Duration.ofMinutes(2)),
                BEAUTY_PAGE, defaults.entryTtl(Duration.ofMinutes(2)),
                ADMIN_DASHBOARD, defaults.entryTtl(Duration.ofSeconds(30)));
        return RedisCacheManager.builder(connectionFactory)
                .cacheDefaults(defaults)
                .withInitialCacheConfigurations(cachePolicies)
                .build();
    }

    @Bean
    @ConditionalOnProperty(prefix = "nova.redis", name = "cache-enabled", havingValue = "false", matchIfMissing = true)
    CacheManager localCacheManager(@Value("${nova.cache.local-max-entries:500}") int maxEntries) {
        int maximum = Math.max(10, Math.min(10000, maxEntries));
        SimpleCacheManager manager = new SimpleCacheManager();
        manager.setCaches(List.of(
                new BoundedLocalCache(PRODUCTS, maximum, Duration.ofSeconds(30)),
                new BoundedLocalCache(PRODUCT, maximum, Duration.ofSeconds(30)),
                new BoundedLocalCache(CATEGORIES, maximum, Duration.ofMinutes(10)),
                new BoundedLocalCache(CATEGORY_TREE, maximum, Duration.ofMinutes(10)),
                new BoundedLocalCache(BRANDS, maximum, Duration.ofMinutes(10)),
                new BoundedLocalCache(SEARCH_SUGGESTIONS, maximum, Duration.ofSeconds(30)),
                new BoundedLocalCache(STOREFRONT_HOMEPAGE, maximum, Duration.ofMinutes(2)),
                new BoundedLocalCache(BEAUTY_PAGE, maximum, Duration.ofMinutes(2)),
                new BoundedLocalCache(ADMIN_DASHBOARD, maximum, Duration.ofSeconds(30))));
        return manager;
    }

    @Bean("catalogSearchKeyGenerator")
    KeyGenerator catalogSearchKeyGenerator() {
        return (target, method, params) -> {
            try {
                byte[] raw = java.util.Arrays.deepToString(params).getBytes(StandardCharsets.UTF_8);
                return "search-v1:" + HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(raw));
            } catch (NoSuchAlgorithmException impossible) {
                throw new IllegalStateException("SHA-256 is unavailable", impossible);
            }
        };
    }

    @Override
    public CacheErrorHandler errorHandler() {
        return new CacheErrorHandler() {
            @Override
            public void handleCacheGetError(RuntimeException error, org.springframework.cache.Cache cache, Object key) {
                log.warn("Cache read failed for {}; continuing with PostgreSQL", cache.getName());
            }

            @Override
            public void handleCachePutError(RuntimeException error, org.springframework.cache.Cache cache, Object key, Object value) {
                log.warn("Cache write failed for {}; PostgreSQL remains authoritative", cache.getName());
            }

            @Override
            public void handleCacheEvictError(RuntimeException error, org.springframework.cache.Cache cache, Object key) {
                log.warn("Cache eviction failed for {}; entry will expire by TTL", cache.getName());
            }

            @Override
            public void handleCacheClearError(RuntimeException error, org.springframework.cache.Cache cache) {
                log.warn("Cache clear failed for {}; entries will expire by TTL", cache.getName());
            }
        };
    }
}
