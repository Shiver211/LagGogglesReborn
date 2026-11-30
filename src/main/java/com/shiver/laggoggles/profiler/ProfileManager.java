package com.shiver.laggoggles.profiler;

import com.shiver.laggoggles.LagGoggles;
import com.shiver.laggoggles.api.event.LagGogglesEvent;
import com.shiver.laggoggles.packet.ObjectData;
import com.shiver.laggoggles.util.ThreadChecker;

import net.minecraft.client.Minecraft;
import net.minecraft.command.ICommandSender;
import net.minecraft.util.IThreadListener;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.util.EnumMap;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/** One WORLD session per server and one independent FPS session per client, even in single player. */
public final class ProfileManager {

    public static final Object LOCK = new Object();
    public static final AtomicReference<ProfileResult> LAST_PROFILE_RESULT = new AtomicReference<>();
    public static volatile boolean PROFILER_ENABLED_UPDATE_SAFE;

    private static volatile ProfileResult worldResult;
    private static final EnumMap<ScanType, Session> active = new EnumMap<>(ScanType.class);
    private static final ScheduledThreadPoolExecutor timer =
            new ScheduledThreadPoolExecutor(1, r -> daemon(r, "timer"));
    private static final ExecutorService events =
            Executors.newSingleThreadExecutor(r -> daemon(r, "result events"));

    static {
        timer.setRemoveOnCancelPolicy(true);
    }

    private ProfileManager() {
    }

    private static Thread daemon(Runnable task, String role) {
        Thread thread = new Thread(task, "LagGoggles " + role);
        thread.setDaemon(true);
        return thread;
    }

    private static final class Session {

        final Recording recording;
        final CompletableFuture<ProfileResult> result = new CompletableFuture<>();
        ScheduledFuture<?> alarm;

        Session(int seconds) {
            recording = new Recording(System.nanoTime(), TimeUnit.SECONDS.toNanos(seconds));
        }
    }

    public static boolean isRunning(ScanType type) {
        synchronized (LOCK) {
            return active.containsKey(type);
        }
    }

    public static ProfileResult latestWorld() {
        return worldResult;
    }

    /** -1 when idle; otherwise the remaining observation time rounded up to whole seconds. */
    public static long fpsSecondsLeft(long now) {
        Recording r = Samples.frames;
        if (r == null) return -1;
        long remaining = Math.max(0L, r.duration - Math.max(0L, now - r.start));
        return TimeUnit.NANOSECONDS.toSeconds(remaining + TimeUnit.SECONDS.toNanos(1) - 1);
    }

    public static ProfileResult latest() {
        ProfileResult display = LAST_PROFILE_RESULT.get();
        if (display == null || ThreadChecker.getThreadType() == TimingManager.EventTimings.ThreadType.SERVER) {
            return worldResult;
        }
        return display;
    }

    public static CompletableFuture<ProfileResult> startAsync(int seconds, ScanType type, ICommandSender sender) {
        return start(seconds, type, true);
    }

    private static CompletableFuture<ProfileResult> start(int seconds, ScanType type, boolean asyncEvent) {
        if (seconds < 1 || (type != ScanType.FPS && type != ScanType.WORLD)) {
            throw new IllegalArgumentException("Expected seconds > 0 and WORLD or FPS");
        }
        IThreadListener owner = type == ScanType.WORLD
                ? FMLCommonHandler.instance().getMinecraftServerInstance()
                : client();
        if (owner == null) {
            throw new IllegalStateException("No active world on this side");
        }
        synchronized (LOCK) {
            if (active.containsKey(type)) {
                throw new IllegalStateException(type + " profiler already running");
            }
            Session scan = new Session(seconds);
            active.put(type, scan);
            publish();
            scan.alarm = timer.schedule(() -> {
                try {
                    owner.addScheduledTask(() -> finish(type, scan, asyncEvent));
                } catch (RuntimeException failure) {
                    fail(type, scan, failure);
                }
            }, seconds, TimeUnit.SECONDS);
            return scan.result;
        }
    }

    private static IThreadListener client() {
        return FMLCommonHandler.instance().getSide().isClient() ? clientWorld() : null;
    }

    @SideOnly(net.minecraftforge.fml.relauncher.Side.CLIENT)
    private static IThreadListener clientWorld() {
        Minecraft mc = Minecraft.getMinecraft();
        return mc.world == null ? null : mc;
    }

    private static void publish() {
        Session world = active.get(ScanType.WORLD);
        Session fps = active.get(ScanType.FPS);
        Samples.world = world == null ? null : world.recording;
        Samples.frames = fps == null ? null : fps.recording;
        PROFILER_ENABLED_UPDATE_SAFE = !active.isEmpty();
    }

    private static void finish(ScanType type, Session scan, boolean asyncEvent) {
        synchronized (LOCK) {
            if (active.get(type) != scan) {
                return;
            }
            scan.recording.seal();
        }
        try {
            ProfileResult snapshot = SnapshotBuilder.build(scan.recording, type);
            synchronized (LOCK) {
                if (active.get(type) != scan) {
                    return;
                }
                active.remove(type);
                publish();
                if (type == ScanType.WORLD) {
                    worldResult = snapshot;
                }
                if (type == ScanType.FPS || !snapshot.getSide().isClient()) {
                    LAST_PROFILE_RESULT.set(snapshot);
                }
            }
            EnumMap<ObjectData.Type, Integer> kinds = new EnumMap<>(ObjectData.Type.class);
            for (ObjectData row : snapshot.getData()) {
                kinds.merge(row.type, 1, Integer::sum);
            }
            LagGoggles.LOGGER.info(
                    "{} scan: {} ticks, {} frames, rows={}",
                    type, snapshot.getTickCount(), snapshot.getTotalFrames(), kinds);
            if (asyncEvent) {
                events.execute(() -> post(new LagGogglesEvent.LocalResult(snapshot)));
            }
            scan.result.complete(snapshot);
        } catch (RuntimeException ex) {
            fail(type, scan, ex);
        }
    }

    private static void fail(ScanType type, Session scan, Throwable ex) {
        synchronized (LOCK) {
            if (active.remove(type, scan)) {
                publish();
            }
        }
        LagGoggles.LOGGER.error("Cannot finish {} scan", type, ex);
        scan.result.completeExceptionally(ex);
    }

    /** 5.9 blocking contract: cannot be used on a Minecraft thread; fires LocalResult on its caller. */
    public static ProfileResult runProfiler(int seconds, ScanType type, ICommandSender sender) {
        if (ThreadChecker.getThreadType() != TimingManager.EventTimings.ThreadType.ASYNC) {
            throw new IllegalStateException("Use startAsync on the game thread");
        }
        ProfileResult result = start(seconds, type, false).join();
        post(new LagGogglesEvent.LocalResult(result));
        return result;
    }

    private static void post(LagGogglesEvent event) {
        try {
            MinecraftForge.EVENT_BUS.post(event);
        } catch (RuntimeException ex) {
            LagGoggles.LOGGER.error("Profile result listener failed", ex);
        }
    }

    public static void postReceived(ProfileResult result) {
        events.execute(() -> post(new LagGogglesEvent.ReceivedFromServer(result)));
    }

    public static void resetWorld() {
        reset(ScanType.WORLD);
    }

    public static void resetClient() {
        reset(ScanType.FPS);
    }

    private static void reset(ScanType type) {
        Session scan;
        synchronized (LOCK) {
            scan = active.remove(type);
            if (scan != null) {
                scan.recording.seal();
                scan.alarm.cancel(false);
                publish();
            }
            if (type == ScanType.WORLD) {
                // Do not erase an independent FPS report in the integrated JVM.
                LAST_PROFILE_RESULT.compareAndSet(worldResult, null);
                worldResult = null;
            } else {
                LAST_PROFILE_RESULT.set(null);
            }
        }
        if (scan != null) {
            scan.result.completeExceptionally(new CancellationException("World closed"));
        }
    }
}
