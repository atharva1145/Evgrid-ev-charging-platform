package com.evgrid.common.infra;

import java.time.Duration;
import java.util.Optional;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "evgrid.infra.mode", havingValue = "distributed")
public class RedisAvailabilityCache implements AvailabilityCache {

    private final StringRedisTemplate redisTemplate;

    public RedisAvailabilityCache(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Override
    public void put(String key, String jsonSnapshot) {
        redisTemplate.opsForValue().set(key, jsonSnapshot, Duration.ofMinutes(15));
    }

    @Override
    public Optional<String> get(String key) {
        return Optional.ofNullable(redisTemplate.opsForValue().get(key));
    }

    @Override
    public void evict(String key) {
        redisTemplate.delete(key);
    }
}
