package com.ecom.platform.common.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.data.redis.serializer.StringRedisSerializer;

import java.time.Duration;

/**
 * WHY @EnableCaching lives here: activates Spring's @Cacheable/@CacheEvict
 * annotation processing (used on ProductService/CategoryService below) -
 * without it those annotations are silently ignored, no error, just no
 * caching happening - a common, hard-to-notice mistake.
 */
@Configuration
@EnableCaching
public class RedisConfig {

    /**
     * WHY a custom RedisTemplate<String, Object> instead of the
     * auto-configured default: Spring Boot's default RedisTemplate uses
     * JDK Java serialization for values - which produces BINARY, not
     * human-readable data in Redis (you can't casually inspect it with
     * `redis-cli GET key` and read the result), is brittle across class
     * changes (renaming a field breaks deserializing old cached data),
     * and is LARGER over the wire than JSON. Explicitly wiring
     * GenericJackson2JsonRedisSerializer stores everything as readable
     * JSON instead - directly used by RedisCartServiceImpl below.
     */
    @Bean
    public RedisTemplate<String, Object> redisTemplate(RedisConnectionFactory connectionFactory) {
        RedisTemplate<String, Object> template = new RedisTemplate<>();
        template.setConnectionFactory(connectionFactory);
        template.setKeySerializer(new StringRedisSerializer());
        template.setValueSerializer(jsonSerializer());
        template.setHashKeySerializer(new StringRedisSerializer());
        template.setHashValueSerializer(jsonSerializer());
        template.afterPropertiesSet();
        return template;
    }

    /**
     * WHY a Duration-based per-cache TTL setup, not one global TTL: a
     * product detail page and a category tree have very different
     * "staleness tolerance" - products change more often (price, stock)
     * than the category tree (rarely restructured). Configuring TTLs per
     * cache name lets @Cacheable("products") and @Cacheable("categories")
     * expire on independently appropriate schedules.
     */
    @Bean
    public CacheManager cacheManager(RedisConnectionFactory connectionFactory) {
        RedisCacheConfiguration defaultConfig = RedisCacheConfiguration.defaultCacheConfig()
                .entryTtl(Duration.ofMinutes(10))
                .disableCachingNullValues() // WHY: prevents caching a "not found" result forever
                .serializeValuesWith(RedisSerializationContext.SerializationPair.fromSerializer(jsonSerializer()));

        return RedisCacheManager.builder(connectionFactory)
                .cacheDefaults(defaultConfig)
                .withCacheConfiguration("products", defaultConfig.entryTtl(Duration.ofMinutes(5)))
                .withCacheConfiguration("categoryTree", defaultConfig.entryTtl(Duration.ofMinutes(30)))
                .build();
    }

    private GenericJackson2JsonRedisSerializer jsonSerializer() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule()); // WHY: LocalDateTime fields (createdAt etc.) need this to serialize correctly
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        // WHY GenericJackson2JsonRedisSerializer specifically (not plain
        // Jackson2JsonRedisSerializer<T>): it embeds the actual Java CLASS
        // NAME into the JSON (@class field), so ONE serializer can
        // correctly deserialize DIFFERENT types (ProductResponse today,
        // CategoryResponse tomorrow) stored under different cache names -
        // a type-specific serializer would need one bean per cached type.
        return new GenericJackson2JsonRedisSerializer(mapper);
    }
}