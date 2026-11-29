package com.shiver.laggoggles.server;

import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PlayerCooldownTest {
    @Test
    void onlyAcceptedRequestsUpdateTheCooldown() {
        PlayerCooldown cooldown = new PlayerCooldown();
        UUID player = new UUID(0L, 1L);
        long now = TimeUnit.SECONDS.toNanos(10);
        assertEquals(0, cooldown.secondsLeft(player, 2, now));
        assertEquals(0, cooldown.secondsLeft(player, 2, now));
        cooldown.mark(player, now);
        assertEquals(2, cooldown.secondsLeft(player, 2, now + 1));
        assertEquals(1, cooldown.secondsLeft(player, 2, now + TimeUnit.SECONDS.toNanos(2) - 1));
        assertEquals(0, cooldown.secondsLeft(player, 2, now + TimeUnit.SECONDS.toNanos(2)));
    }

    @Test
    void cooldownsArePerPlayerAndClearOnWorldReset() {
        UUID player = new UUID(0L, 1L);
        UUID otherPlayer = new UUID(0L, 2L);
        PlayerCooldown start = new PlayerCooldown();
        PlayerCooldown result = new PlayerCooldown();
        start.mark(player, 0L);
        assertEquals(120, start.secondsLeft(player, 120, 0L));
        assertEquals(0, start.secondsLeft(otherPlayer, 120, 0L));
        assertEquals(0, result.secondsLeft(player, 30, 0L));
        assertEquals(0, start.secondsLeft(player, 0, 0L));
        start.clear();
        assertEquals(0, start.secondsLeft(player, 120, 0L));
    }
}
