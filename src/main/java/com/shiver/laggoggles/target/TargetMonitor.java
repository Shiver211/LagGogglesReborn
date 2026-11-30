package com.shiver.laggoggles.target;

import net.minecraft.world.World;
import java.util.concurrent.TimeUnit;

/** At most one independent session per logical side, including in an integrated server. */
public final class TargetMonitor {
    public static final TargetMonitor CLIENT = new TargetMonitor(), SERVER = new TargetMonitor();
    private volatile Session active;

    private static final class Session {
        final TargetBinding target;
        final TargetRecording recording;
        boolean replaced;
        Session(TargetBinding target, int seconds) {
            this.target = target;
            recording = new TargetRecording(System.nanoTime(), TimeUnit.SECONDS.toNanos(seconds));
        }
    }

    public boolean running() { return active != null; }

    public void start(TargetBinding target, int seconds) {
        if (running() || seconds <= 0) throw new IllegalStateException();
        Session s = new Session(target, seconds);
        active = s;
        s.recording.startSampling();
    }

    public static TargetRecording object(Object object, boolean render) {
        if (object == null) return null;
        Session s = CLIENT.active;
        if (s == null || (object != s.target.entity && object != s.target.tile)) {
            s = SERVER.active;
            if (s == null || (object != s.target.entity && object != s.target.tile)) return null;
        }
        return s.replaced ? null : s.recording.enter(render, System.nanoTime());
    }

    public static TargetRecording block(Object block, Object world, Object pos) {
        Session s = SERVER.active;
        if (s == null || s.target.world != world) s = CLIENT.active;
        if (s == null || s.target.world != world || s.target.block != block || s.target.pos == null
                || !s.target.pos.equals(pos) || s.replaced) return null;
        return s.recording.enter(false, System.nanoTime());
    }

    public void replaced(World world, Object pos) {
        Session s = active;
        if (s != null && s.target.world == world && s.target.pos != null && s.target.pos.equals(pos)) s.replaced = true;
    }

    public void frame() {
        Session s = active;
        if (s != null) s.recording.period(true, System.nanoTime());
    }

    public TargetReport tick(World world) {
        Session s = active;
        if (s == null) return null;
        long now = System.nanoTime();
        s.recording.period(false, now);
        String reason = s.replaced ? "replaced" : s.target.lost(world);
        if (reason == null && !s.recording.expired(now)) return null;
        return finish(reason == null ? "done" : reason);
    }

    public TargetReport finish(String reason) {
        Session s = active;
        active = null;
        return s == null ? null : s.recording.finish(reason, System.nanoTime());
    }
}
