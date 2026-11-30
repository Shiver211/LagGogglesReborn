package com.shiver.laggoggles.server;

import com.shiver.laggoggles.CommonProxy;
import com.shiver.laggoggles.LagGoggles;
import com.shiver.laggoggles.packet.SPacketMessage;
import com.shiver.laggoggles.packet.SPacketProfileStatus;
import com.shiver.laggoggles.packet.SPacketServerData;
import com.shiver.laggoggles.profiler.ProfileManager;
import com.shiver.laggoggles.profiler.ProfileResult;
import com.shiver.laggoggles.profiler.ScanType;
import com.shiver.laggoggles.util.Perms;
import com.shiver.laggoggles.util.RunInServerThread;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.text.TextComponentString;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static com.shiver.laggoggles.util.Perms.Permission.FULL;
import static com.shiver.laggoggles.util.Perms.Permission.GET;
import static com.shiver.laggoggles.util.Perms.Permission.START;

/** 命令与网络共用；除停服清理外，所有方法只在服务端主线程调用。 */
public final class ServerProfiling {
    private static final PlayerCooldown START_COOLDOWN = new PlayerCooldown();
    private static final PlayerCooldown RESULT_COOLDOWN = new PlayerCooldown();

    private static ActiveScan activeScan;

    private ServerProfiling() {
    }

    public static void start(MinecraftServer server, ICommandSender sender, int seconds, boolean sendResultPacket)
            throws CommandException {
        EntityPlayerMP player = Perms.getPlayer(sender);
        checkStart(sender, seconds);

        CompletableFuture<ProfileResult> future;
        try {
            future = ProfileManager.startAsync(seconds, ScanType.WORLD, sender);
        } catch (IllegalArgumentException e) {
            throw new CommandException("Invalid profile duration.");
        } catch (IllegalStateException e) {
            throw new CommandException("Profiler is already running.");
        }
        long now = System.nanoTime();
        markStart(player, now);

        ActiveScan scan = new ActiveScan(sender.getName(), seconds, now);
        activeScan = scan;
        NetHandlerPlayServer requester = player == null ? null : player.connection;
        SPacketProfileStatus start = new SPacketProfileStatus(true, scan.seconds, scan.issuer);
        RequestDataHandler.forEachClient(server, client -> {
            if (Perms.hasPermission(client, GET)) {
                CommonProxy.sendTo(start, client);
            }
        });
        future.whenComplete((result, error) -> RunInServerThread.execute(server, () ->
                finish(server, scan, sender, requester, sendResultPacket, result != null, error)));
    }

    static void checkStart(ICommandSender sender, int seconds) throws CommandException {
        Perms.Permission permission = require(sender, START);
        if (seconds <= 0) {
            throw new CommandException("Profile time must be positive.");
        }
        if (permission != FULL && seconds > ServerConfig.NON_OPS_MAX_PROFILE_TIME) {
            throw new CommandException("Profile time is too long! You can profile up to "
                    + ServerConfig.NON_OPS_MAX_PROFILE_TIME + " seconds.");
        }
        if (activeScan != null || ProfileManager.isRunning(ScanType.WORLD) || TargetServer.running()) {
            throw new CommandException("Profiler is already running.");
        }

        EntityPlayerMP player = Perms.getPlayer(sender);
        long now = System.nanoTime();
        boolean useCooldown = player != null && permission != FULL;
        if (useCooldown) {
            checkCooldown(START_COOLDOWN, player, ServerConfig.NON_OPS_PROFILE_COOL_DOWN_SECONDS, now);
        }
    }

    static void markStart(EntityPlayerMP player, long now) {
        if (player != null && Perms.getPermission(player) != FULL) START_COOLDOWN.mark(player.getUniqueID(), now);
    }

    public static ProfileResult requestResult(ICommandSender sender) throws CommandException {
        Perms.Permission permission = require(sender, GET);
        ProfileResult result = ProfileManager.latestWorld();
        if (result == null) {
            throw new CommandException("No data available.");
        }
        EntityPlayerMP player = Perms.getPlayer(sender);
        if (player != null && permission != FULL) {
            long now = System.nanoTime();
            checkCooldown(RESULT_COOLDOWN, player, ServerConfig.NON_OPS_REQUEST_LAST_SCAN_DATA_TIMEOUT, now);
            RESULT_COOLDOWN.mark(player.getUniqueID(), now);
        }
        return result;
    }

    static void sendActiveStatus(EntityPlayerMP player) {
        ActiveScan scan = activeScan;
        if (scan != null && Perms.hasPermission(player, GET)) {
            long elapsed = TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - scan.startedAt);
            int remaining = (int) Math.max(0L, scan.seconds - elapsed);
            CommonProxy.sendTo(new SPacketProfileStatus(true, remaining, scan.issuer), player);
        }
    }

    private static void finish(MinecraftServer server, ActiveScan scan, ICommandSender sender,
                               NetHandlerPlayServer requester, boolean sendResultPacket,
                               boolean completed, Throwable error) {
        if (activeScan != scan) {
            return;
        }
        activeScan = null;
        SPacketProfileStatus stop = new SPacketProfileStatus(false, scan.seconds, scan.issuer);
        RequestDataHandler.forEachClient(server, player -> {
            CommonProxy.sendTo(stop, player);
            CommonProxy.sendTo(new SPacketServerData(player), player);
        });

        if (error != null) {
            LagGoggles.LOGGER.warn("WORLD profiling failed", error);
        }
        ProfileResult result = completed && error == null ? ProfileManager.latestWorld() : null;
        EntityPlayerMP player = RunInServerThread.currentPlayer(requester);
        if (sendResultPacket) {
            if (player != null) {
                if (result != null) {
                    CommonProxy.sendTo(result, player);
                } else {
                    String msg = error == null ? "No data available." : "Profiling failed.";
                    CommonProxy.sendTo(new SPacketMessage(msg), player);
                }
            }
        } else if (requester == null || player != null) {
            String message = result != null
                    ? "LagGoggles: You can see results using /laggoggles dump"
                    : (error == null ? "No data available." : "Profiling failed.");
            (player == null ? sender : player).sendMessage(new TextComponentString(message));
        }
    }

    private static Perms.Permission require(ICommandSender sender, Perms.Permission required) throws CommandException {
        Perms.Permission permission = Perms.getPermission(sender);
        if (!permission.allows(required)) {
            throw new CommandException("No permission");
        }
        return permission;
    }

    private static void checkCooldown(PlayerCooldown cooldown, EntityPlayerMP player, int limit, long now)
            throws CommandException {
        long remaining = cooldown.secondsLeft(player.getUniqueID(), limit, now);
        if (remaining > 0) {
            throw new CommandException("Please wait " + remaining + " seconds.");
        }
    }

    public static void reset() {
        activeScan = null;
        START_COOLDOWN.clear();
        RESULT_COOLDOWN.clear();
    }

    private static final class ActiveScan {
        private final String issuer;
        private final int seconds;
        private final long startedAt;

        private ActiveScan(String issuer, int seconds, long startedAt) {
            this.issuer = issuer;
            this.seconds = seconds;
            this.startedAt = startedAt;
        }
    }
}
