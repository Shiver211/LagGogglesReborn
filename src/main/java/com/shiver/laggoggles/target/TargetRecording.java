package com.shiver.laggoggles.target;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadInfo;
import java.lang.management.ThreadMXBean;
import java.util.HashMap;
import java.util.Map;

/** The measured thread owns timings; the sampler never reads a Minecraft object. */
public final class TargetRecording {
    private final Thread owner = Thread.currentThread();
    private final TargetReport report = new TargetReport();
    private final Map<String, Long> ticks = new HashMap<>(), renders = new HashMap<>();
    private final long start, duration;
    private Thread sampler;
    private long entered;
    private boolean rendering;
    private volatile boolean closed;
    // Odd only inside a matched callback. Every new invocation gets a different stamp.
    private volatile long stamp;

    TargetRecording(long start, long duration) {
        this.start = start;
        this.duration = duration;
    }

    void startSampling() {
        sampler = new Thread(this::sampleLoop, "LagGoggles target sampler");
        sampler.setDaemon(true);
        sampler.start();
    }

    boolean expired(long now) { return now - start >= duration; }

    TargetRecording enter(boolean render, long now) {
        if (Thread.currentThread() != owner || (stamp & 1) != 0 || closed || expired(now)) return null;
        entered = now;
        rendering = render;
        stamp++;
        return this;
    }

    public static void end(TargetRecording recording) {
        if (recording != null) recording.leave(System.nanoTime());
    }

    void leave(long now) {
        stamp++;
        long ns = Math.min(now - start, duration) - (entered - start);
        TargetReport.Stats stats = rendering ? report.render : report.tick;
        stats.calls++;
        stats.total += ns;
        stats.peak = Math.max(stats.peak, ns);
    }

    void period(boolean frame, long now) {
        if (!expired(now)) (frame ? report.render : report.tick).periods++;
    }

    private void sampleLoop() {
        ThreadMXBean bean = ManagementFactory.getThreadMXBean();
        try {
            while (!closed && !expired(System.nanoTime())) {
                Thread.sleep(5);
                long scope = stamp;
                if ((scope & 1) == 0) continue;
                boolean render = rendering;
                ThreadInfo thread = bean.getThreadInfo(owner.getId(), 16);
                if (thread != null && !expired(System.nanoTime())) sample(scope, render, thread.getStackTrace());
            }
        } catch (InterruptedException stopped) {
            // A finished or disconnected session wakes the sampler immediately.
        }
    }

    synchronized void sample(long scope, boolean render, StackTraceElement[] trace) {
        if (closed || (scope & 1) == 0 || scope != stamp || trace.length == 0) return;
        StringBuilder stack = new StringBuilder();
        for (StackTraceElement frame : trace) {
            if (stack.length() > 0) stack.append('\n');
            String line = frame.toString();
            stack.append(line, 0, Math.min(line.length(), 180));
        }
        Map<String, Long> counts = render ? renders : ticks;
        (render ? report.render : report.tick).samples++;
        String key = stack.toString();
        if (counts.size() < 256 || counts.containsKey(key)) counts.merge(key, 1L, Long::sum);
    }

    synchronized TargetReport finish(String reason, long now) {
        closed = true;
        if (sampler != null) sampler.interrupt();
        report.elapsed = Math.min(now - start, duration);
        report.reason = reason;
        top(ticks, report.tick);
        top(renders, report.render);
        return report;
    }

    private static void top(Map<String, Long> counts, TargetReport.Stats stats) {
        counts.entrySet().stream().sorted(Map.Entry.<String, Long>comparingByValue().reversed()
                .thenComparing(Map.Entry.comparingByKey())).limit(TargetReport.TOP)
                .forEach(e -> stats.stacks.put(e.getKey(), e.getValue()));
    }
}
