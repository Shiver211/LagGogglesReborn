package com.shiver.laggoggles.profiler;

import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class RecordingTest {
    @Test
    void timingsAreKeyedByDimensionAndObject() {
        Recording r = new Recording(100, 1000);
        UUID a = new UUID(0, 7);
        UUID b = new UUID(0, 8);
        r.entity(0, a, 102, 110);
        r.entity(0, a, 400, 404);
        r.entity(-1, a, 150, 156);
        r.entity(0, b, 102, 111);
        r.block(0, -27L, 105, 107);
        r.block(0, -27L, 210, 220);
        assertEquals(12, r.dimensions.get(0).entities.getLong(a));
        assertEquals(9, r.dimensions.get(0).entities.getLong(b));
        assertEquals(6, r.dimensions.get(-1).entities.getLong(a));
        assertEquals(12, r.dimensions.get(0).blocks.get(-27L));
    }

    @Test
    void lateCallbacksNeverLeakIntoTheNextScan() {
        Recording old = new Recording(20, 50);
        Recording next = new Recording(90, 50);
        old.block(0, 7, 65, 130);
        old.seal();
        old.block(0, 7, 66, 67);
        next.block(0, 7, 65, 130);
        next.block(0, 7, 140, 190);
        assertEquals(5, old.dimensions.get(0).blocks.get(7));
        assertTrue(next.dimensions.isEmpty());
        next.block(0, 7, 100, 130);
        assertEquals(30, next.dimensions.get(0).blocks.get(7));
    }

    @Test
    void ticksAndFramesAreActualNotificationsInsideTheirOwnWindow() {
        Recording world = new Recording(10, 10);
        Recording fps = new Recording(10, 10);
        for (long t : new long[]{9, 10, 12, 19, 20}) {
            world.count(t);
        }
        fps.count(14);
        fps.seal();
        fps.count(15);
        assertEquals(3, world.count);
        assertEquals(1, fps.count);
    }

    @Test
    void subscribersAggregateByOwnerEventAndThreadEvenWithConcurrentCalls() {
        Recording r = new Recording(1, 100);
        TimingManager.EventTimings server = new TimingManager.EventTimings(
                "Machines", String.class, TimingManager.EventTimings.ThreadType.SERVER);
        TimingManager.EventTimings async = new TimingManager.EventTimings(
                "Machines", String.class, TimingManager.EventTimings.ThreadType.ASYNC);
        IntStream.range(0, 1000).parallel().forEach(i -> r.event(server, 5, 7));
        r.event(async, 5, 9);
        r.event(new TimingManager.EventTimings("Machines", String.class, server.threadType), 5, 7);
        assertEquals(2002, r.events.getLong(server));
        assertEquals(4, r.events.getLong(async));
        assertEquals(2, r.events.size());
    }

    @Test
    void timestampsRemainValidAcrossNanoTimeWrap() {
        Recording r = new Recording(Long.MAX_VALUE - 5, 20);
        r.block(1, 3, Long.MAX_VALUE - 2, Long.MIN_VALUE + 3);
        assertEquals(6, r.dimensions.get(1).blocks.get(3));
    }
}
