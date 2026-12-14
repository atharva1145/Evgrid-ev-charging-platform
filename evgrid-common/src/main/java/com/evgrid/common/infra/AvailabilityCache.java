package com.evgrid.common.infra;

import java.util.Optional;

public interface AvailabilityCache {
    void put(String key, String jsonSnapshot);

    Optional<String> get(String key);

    void evict(String key);
}
