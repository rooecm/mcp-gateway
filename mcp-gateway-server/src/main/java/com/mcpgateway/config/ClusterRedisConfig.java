package com.mcpgateway.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.ReactiveRedisConnectionFactory;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.data.redis.serializer.StringRedisSerializer;

/**
 * Provides the {@link ReactiveRedisTemplate} bean used by cluster sync
 * components for Redis Pub/Sub communication.
 * <p>
 * Uses {@link StringRedisSerializer} for both keys and values so that the
 * JSON payload is stored and read as plain strings. The actual JSON
 * serialization/deserialization is handled manually by the publisher and
 * listener using Jackson {@code ObjectMapper}.
 */
@Configuration
public class ClusterRedisConfig {

    /**
     * Creates a {@link ReactiveRedisTemplate} with String serializers.
     *
     * @param factory the reactive Redis connection factory (auto-configured by Spring Boot)
     * @return a reactive Redis template for String-to-String operations
     */
    @Bean
    public ReactiveRedisTemplate<String, String> clusterRedisTemplate(
            ReactiveRedisConnectionFactory factory) {
        RedisSerializationContext<String, String> context = RedisSerializationContext
                .<String, String>newSerializationContext()
                .key(StringRedisSerializer.UTF_8)
                .value(StringRedisSerializer.UTF_8)
                .hashKey(StringRedisSerializer.UTF_8)
                .hashValue(StringRedisSerializer.UTF_8)
                .build();
        return new ReactiveRedisTemplate<>(factory, context);
    }
}
