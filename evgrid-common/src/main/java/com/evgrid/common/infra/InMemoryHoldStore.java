package com.evgrid.common.infra;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "evgrid.infra.mode", havingValue = "local", matchIfMissing = true)
public class InMemoryHoldStore implements HoldStore {

    private record HoldEntry(String ownerToken, Instant expiresAt) {
        boolean isExpired(Instant now) {
            return !expiresAt.isAfter(now);
        }
    }

    private final ConcurrentHashMap<String, HoldEntry> holds = new ConcurrentHashMap<>();

    @Override
    public boolean acquireHold(String holdKey, String ownerToken, Duration ttl) {
        Instant now = Instant.now();
        Instant expiresAt = now.plus(ttl);
        AtomicBoolean acquired = new AtomicBoolean(false);
        holds.compute(holdKey, (k, existing) -> {
            if (existing == null || existing.isExpired(now) || existing.ownerToken().equals(ownerToken)) {
                acquired.set(true);
                return new HoldEntry(ownerToken, expiresAt);
            }
            return existing;
        });
        return acquired.get();
    }

    @Override
    public boolean releaseHold(String holdKey, String ownerToken) {
        AtomicBoolean released = new AtomicBoolean(false);
        holds.computeIfPresent(holdKey, (k, existing) -> {
            if (existing.ownerToken().equals(ownerToken)) {
                released.set(true);
                return null;
            }
            return existing;
        });
        return released.get();
    }

    @Override
    public void forceRelease(String holdKey) {
        holds.remove(holdKey);
    }

    @Override
    public Optional<String> getHoldOwner(String holdKey) {
        Instant now = Instant.now();
        HoldEntry entry = holds.get(holdKey);
        if (entry == null) {
            return Optional.empty();
        }
        if (entry.isExpired(now)) {
            holds.remove(holdKey, entry);
            return Optional.empty();
        }
        return Optional.of(entry.ownerToken());
    }

    @Override
    public long getRemainingTtlSeconds(String holdKey) {
        Instant now = Instant.now();
        HoldEntry entry = holds.get(holdKey);
        if (entry == null || entry.isExpired(now)) {
            return 0L;
        }
        return Math.max(0L, Duration.between(now, entry.expiresAt()).toSeconds());
    }
}
