package com.shiver.laggoggles.util;

import com.shiver.laggoggles.client.ClientConfig;
import com.shiver.laggoggles.client.gui.GuiScanResultsWorld.LagSource;
import com.shiver.laggoggles.packet.ObjectData;
import com.shiver.laggoggles.profiler.ProfileResult;
import com.shiver.laggoggles.profiler.TimingManager.EventTimings.ThreadType;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public final class Calculations {
    public static final double NANOS_IN_A_TICK = 50_000_000d;

    private Calculations() {
    }

    private static double ratio(double value, double max) {
        return max > 0 ? value / max : 0;
    }

    private static double heatLevel(double value, double max) {
        return Math.min(100, 100 * ratio(value, max));
    }

    private static double percent(double value, double total) {
        return Math.floor(10000 * ratio(value, total)) / 100;
    }

    public static double heat(long n, ProfileResult r) {
        return heatLevel(muPerTick(n, r), ClientConfig.GRADIENT_MAXED_OUT_AT_MICROSECONDS);
    }

    public static double heatThread(LagSource s, ProfileResult r) {
        ThreadType t = ThreadType.values()[s.data.<Integer>getValue(ObjectData.Entry.EVENT_BUS_THREAD_TYPE)];
        if (t == ThreadType.ASYNC) {
            return 0;
        }
        return t == ThreadType.CLIENT
                ? heatLevel(s.nanos, r.getTotalTime())
                : percent(s.nanos, r.getTickCount() * NANOS_IN_A_TICK);
    }

    public static double heatNF(long n, ProfileResult r) {
        return heatLevel(ratio(n, r.getTotalFrames()), ClientConfig.GRADIENT_MAXED_OUT_AT_NANOSECONDS_FPS);
    }

    public static String NFString(long n, long frames) {
        if (frames == 0) {
            return "—";
        }
        long avg = n / frames;
        return avg > 1000 ? avg / 1000 + "k ns/F" : avg + " ns/F";
    }

    public static String NFStringSimple(long n, long frames) {
        return frames == 0 ? "—" : n / frames + " ns/F";
    }

    public static String tickPercent(long n, ProfileResult r) {
        if (r == null || r.getTickCount() == 0) {
            return "—";
        }
        return percent(n, r.getTickCount() * NANOS_IN_A_TICK) + "%";
    }

    public static String nfPercent(long n, ProfileResult r) {
        if (r == null || r.getTotalFrames() == 0) {
            return "—";
        }
        return percent(n, r.getTotalTime()) + "%";
    }

    public static double muPerTick(long n, ProfileResult r) {
        return r == null ? 0 : muPerTickCustomTotals(n, r.getTickCount());
    }

    public static double muPerTickCustomTotals(long n, long ticks) {
        return ratio(n, ticks) / 1000;
    }

    public static String muPerTickString(long n, ProfileResult r) {
        if (r == null || r.getTickCount() == 0) {
            return "—";
        }
        return (long) muPerTick(n, r) + " µs/t";
    }
}
