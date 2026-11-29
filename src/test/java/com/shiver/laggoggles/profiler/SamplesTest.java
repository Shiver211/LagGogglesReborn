package com.shiver.laggoggles.profiler;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class SamplesTest {
    @AfterEach
    void release() {
        Samples.world = null;
        Samples.frames = null;
    }

    @Test
    void idleHooksDoNotTouchGameObjectsOrStartTimers() {
        assertEquals(0L, Samples.beginWorld());
        assertEquals(0L, Samples.beginFrame());
        assertEquals(0L, Samples.beginEvent());
        Samples.entity(0, null);
        Samples.tile(0, null);
        Samples.block(0, null, null);
        Samples.event(0, null, null);
        Samples.renderedTile(0, null);
        Samples.renderedEntity(0, null);
        Samples.frame();
        Samples.serverTick();
    }

    @Test
    void renderFramesAndServerTicksStayOnTheirOwnSession() {
        Recording world = new Recording(System.nanoTime(), TimeUnit.SECONDS.toNanos(15));
        Samples.world = world;
        assertNotEquals(0L, Samples.beginWorld());
        assertEquals(0L, Samples.beginFrame());
        assertNotEquals(0L, Samples.beginEvent());
        Samples.serverTick();
        Samples.frame();

        Recording fps = new Recording(System.nanoTime(), TimeUnit.SECONDS.toNanos(15));
        Samples.frames = fps;
        Samples.serverTick();
        Samples.frame();
        Samples.frame();
        Samples.frame();

        Samples.world = null;
        Samples.serverTick();
        Samples.frame();
        assertEquals(0L, Samples.beginWorld());
        assertNotEquals(0L, Samples.beginFrame());
        assertNotEquals(0L, Samples.beginEvent());
        assertEquals(2, world.count);
        assertEquals(4, fps.count);
    }
}
