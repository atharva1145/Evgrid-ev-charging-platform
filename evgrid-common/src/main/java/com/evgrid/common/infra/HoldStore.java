package com.evgrid.common.infra;

import java.time.Duration;
import java.util.Optional;

public interface HoldStore {
    boolean acquireHold(String holdKey, String ownerToken, Duration ttl);

    boolean releaseHold(String holdKey, String ownerToken);

    void forceRelease(String holdKey);

    Optional<String> getHoldOwner(String holdKey);

    long getRemainingTtlSeconds(String holdKey);
}
