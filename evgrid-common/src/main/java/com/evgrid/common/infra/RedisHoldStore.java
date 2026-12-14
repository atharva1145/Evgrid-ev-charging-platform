package com.evgrid.common.infra;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "evgrid.infra.mode", havingValue = "distributed")
public class RedisHoldStore implements HoldStore {

    private static final DefaultRedisScript<Long> RELEASE_SCRIPT = new DefaultRedisScript<>(
            "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end",
            Long.class
    );

    private final StringRedisTemplate redisTemplate;

    public RedisHoldStore(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Override
    public boolean acquireHold(String holdKey, String ownerToken, Duration ttl) {
        Boolean ok = redisTemplate.opsForValue().setIfAbsent(holdKey, ownerToken, ttl);
        if (Boolean.TRUE.equals(ok)) {
            return true;
        }
        String current = redisTemplate.opsForValue().get(holdKey);
        if (ownerToken.equals(current)) {
            redisTemplate.expire(holdKey, ttl);
            return true;
        }
        return false;
    }

    @Override
    public boolean releaseHold(String holdKey, String ownerToken) {
        Long result = redisTemplate.execute(RELEASE_SCRIPT, List.of(holdKey), ownerToken);
        return result != null && result > 0;
    }

    @Override
    public void forceRelease(String holdKey) {
        redisTemplate.delete(holdKey);
    }

    @Override
    public Optional<String> getHoldOwner(String holdKey) {
        return Optional.ofNullable(redisTemplate.opsForValue().get(holdKey));
    }

    @Override
    public long getRemainingTtlSeconds(String holdKey) {
        Long ttl = redisTemplate.getExpire(holdKey, TimeUnit.SECONDS);
        return ttl != null && ttl > 0 ? ttl : 0L;
    }
}
