package com.company.boilerplate.config;

import java.time.Duration;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.data.redis.serializer.StringRedisSerializer;

/**
 * Configures the Redis-backed {@link org.springframework.cache.CacheManager}.
 *
 * <p>Active only when {@code app.cache.type=redis} (default). Set {@code app.cache.type=none} to
 * disable caching without changing code (ADR-0401).
 *
 * <p>Cache key MUST contain tenant id — callers inject the tenant via SpEL {@code
 * T(TenantContext).get()} so keys are scoped per tenant (ADR-0401).
 */
@Configuration
@EnableCaching
@ConditionalOnProperty(name = "app.cache.type", havingValue = "redis", matchIfMissing = true)
public class RedisConfig {

    private static final long PRODUCTS_TTL_MINUTES = 10L;

    /**
     * Creates the Redis-backed cache manager with JSON value serialization.
     *
     * @param factory Redis connection factory (auto-configured by Spring Boot)
     * @return cache manager registered as {@code "products"} with TTL-based expiry
     */
    @Bean
    public RedisCacheManager cacheManager(RedisConnectionFactory factory) {
        RedisCacheConfiguration defaultConfig = RedisCacheConfiguration.defaultCacheConfig()
                .entryTtl(Duration.ofMinutes(PRODUCTS_TTL_MINUTES))
                .serializeKeysWith(
                        RedisSerializationContext.SerializationPair.fromSerializer(new StringRedisSerializer()))
                .serializeValuesWith(RedisSerializationContext.SerializationPair.fromSerializer(
                        new GenericJackson2JsonRedisSerializer()));
        return RedisCacheManager.builder(factory)
                .cacheDefaults(defaultConfig)
                .withCacheConfiguration("products", defaultConfig.entryTtl(Duration.ofMinutes(PRODUCTS_TTL_MINUTES)))
                .build();
    }
}
