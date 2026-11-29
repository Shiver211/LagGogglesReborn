package com.shiver.laggoggles.server;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

final class PlayerCooldown {
    private static final long NANOS_PER_SECOND = TimeUnit.SECONDS.toNanos(1);

    private final Map<UUID, Long> lastAccepted = new HashMap<>();

    long secondsLeft(UUID player, int cooldownSeconds, long now) {
        Long last = lastAccepted.get(player);
        if (last == null || cooldownSeconds <= 0) {
            return 0;
        }
        long remaining = TimeUnit.SECONDS.toNanos(cooldownSeconds) - (now - last);
        return remaining <= 0 ? 0 : 1 + (remaining - 1) / NANOS_PER_SECOND;
    }

    void mark(UUID player, long now) {
        lastAccepted.put(player, now);
    }

    void clear() {
        lastAccepted.clear();
    }
}
