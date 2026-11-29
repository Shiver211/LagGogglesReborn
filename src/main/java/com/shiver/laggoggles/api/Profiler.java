package com.shiver.laggoggles.api;

import com.shiver.laggoggles.profiler.ProfileManager;
import com.shiver.laggoggles.profiler.ProfileResult;
import com.shiver.laggoggles.profiler.ScanType;

import net.minecraft.command.ICommandSender;

import java.util.concurrent.CompletableFuture;
import javax.annotation.Nullable;

/** Use startAsync from a game thread. */
public class Profiler {
    public static boolean isProfiling() {
        return ProfileManager.PROFILER_ENABLED_UPDATE_SAFE;
    }

    public static boolean canProfile() {
        return !isProfiling();
    }

    public static ProfileResult runProfiler(int seconds, ScanType type, ICommandSender sender) {
        return ProfileManager.runProfiler(seconds, type, sender);
    }

    public static CompletableFuture<ProfileResult> startAsync(int seconds, ScanType type, ICommandSender sender) {
        return ProfileManager.startAsync(seconds, type, sender);
    }

    @Nullable
    public static ProfileResult getLatestResult() {
        return ProfileManager.latest();
    }
}
