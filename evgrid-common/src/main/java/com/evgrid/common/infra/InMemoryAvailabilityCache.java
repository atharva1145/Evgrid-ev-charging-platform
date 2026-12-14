package com.evgrid.common.infra;

import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "evgrid.infra.mode", havingValue = "local", matchIfMissing = true)
public class InMemoryAvailabilityCache implements AvailabilityCache {

    private final ConcurrentHashMap<String, String> cache = new ConcurrentHashMap<>();

    @Override
    public void put(String key, String jsonSnapshot) {
        cache.put(key, jsonSnapshot);
    }

    @Override
    public Optional<String> get(String key) {
        return Optional.ofNullable(cache.get(key));
    }

    @Override
    public void evict(String key) {
        cache.remove(key);
    }
}
