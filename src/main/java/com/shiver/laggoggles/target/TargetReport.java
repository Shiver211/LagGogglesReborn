package com.shiver.laggoggles.target;

import java.util.LinkedHashMap;
import java.util.Map;

/** Bounded snapshot, independent of Minecraft and the legacy WORLD/FPS format. */
public final class TargetReport {
    public static final int TOP = 6;
    public final Stats tick = new Stats(), render = new Stats();
    public String reason;
    public long elapsed;

    public static final class Stats {
        public long periods, calls, total, peak, samples;
        public final Map<String, Long> stacks = new LinkedHashMap<>();
    }
}
