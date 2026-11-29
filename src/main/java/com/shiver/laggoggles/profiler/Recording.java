package com.shiver.laggoggles.profiler;

import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** One fixed observation window. No live Minecraft object is retained here. */
final class Recording {

    final long start;
    final long duration;
    private boolean sealed;
    long count;

    final Map<Integer, Dimension> dimensions = new HashMap<>();
    final Object2LongOpenHashMap<TimingManager.EventTimings> events = new Object2LongOpenHashMap<>();

    static final class Dimension {

        final Long2LongOpenHashMap blocks = new Long2LongOpenHashMap();
        final Object2LongOpenHashMap<UUID> entities = new Object2LongOpenHashMap<>();
    }

    Recording(long start, long duration) {
        this.start = start;
        this.duration = duration;
    }

    // A hook can return after stop or even during the *next* scan. Never charge its time to the next owner.
    private long elapsed(long from, long until) {
        long offset = from - start;
        if (sealed || offset < 0 || offset >= duration) {
            return 0;
        }
        return Math.max(0L, Math.min(until - start, duration) - offset);
    }

    private Dimension dim(int id) {
        return dimensions.computeIfAbsent(id, ignored -> new Dimension());
    }

    synchronized void block(int dimension, long packedPos, long from, long until) {
        long n = elapsed(from, until);
        if (n > 0) {
            dim(dimension).blocks.addTo(packedPos, n);
        }
    }

    synchronized void entity(int dimension, UUID id, long from, long until) {
        long n = elapsed(from, until);
        if (n > 0) {
            dim(dimension).entities.addTo(id, n);
        }
    }

    synchronized void event(TimingManager.EventTimings key, long from, long until) {
        long n = elapsed(from, until);
        if (n > 0) {
            events.addTo(key, n);
        }
    }

    synchronized void count(long instant) {
        long offset = instant - start;
        if (!sealed && offset >= 0 && offset < duration) {
            count++;
        }
    }

    // Happens-before the main thread traverses the maps, including writes from asynchronous listeners.
    synchronized void seal() {
        sealed = true;
    }
}
