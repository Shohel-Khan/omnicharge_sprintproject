package com.lpu.recharge_service.config;

import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.jsontype.impl.LaissezFaireSubTypeValidator;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.*;
import org.springframework.data.redis.cache.*;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.*;

import java.time.Duration;

/**
 * REDIS CACHE CONFIG — Why Redis instead of simple in-memory?
 * ─────────────────────────────────────────────────────────────
 * Simple (ConcurrentMapCacheManager): stored in JVM heap.
 *   ❌ Lost on service restart
 *   ❌ Not shared across multiple instances (scale-out fails)
 *   ❌ No TTL support
 *
 * Redis: external distributed cache.
 *   ✅ Survives service restarts
 *   ✅ Shared across all instances — scaling works correctly
 *   ✅ TTL: auto-expires stale data (set to 10 minutes here)
 *   ✅ Visible in redis-cli for debugging
 *
 * Caches used in this service:
 *   - "rechargeHistory"  → keyed by userId, TTL 10 min
 */
@Configuration
@EnableCaching
public class CacheConfig {

    @Bean
    public RedisCacheConfiguration redisCacheConfiguration() {
        // Serialize values as JSON (readable in redis-cli) with type info
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        mapper.activateDefaultTyping(
                LaissezFaireSubTypeValidator.instance,
                ObjectMapper.DefaultTyping.NON_FINAL,
                JsonTypeInfo.As.PROPERTY);

        GenericJackson2JsonRedisSerializer serializer =
                new GenericJackson2JsonRedisSerializer(mapper);

        return RedisCacheConfiguration.defaultCacheConfig()
                .entryTtl(Duration.ofMinutes(10))           // auto-expire after 10 mins
                .serializeKeysWith(
                    RedisSerializationContext.SerializationPair
                        .fromSerializer(new StringRedisSerializer()))
                .serializeValuesWith(
                    RedisSerializationContext.SerializationPair
                        .fromSerializer(serializer))
                .disableCachingNullValues();
    }

    @Bean
    public CacheManager cacheManager(RedisConnectionFactory cf) {
        return RedisCacheManager.builder(cf)
                .cacheDefaults(redisCacheConfiguration())
                .withCacheConfiguration("rechargeHistory",
                    redisCacheConfiguration().entryTtl(Duration.ofMinutes(10)))
                .build();
    }
}
