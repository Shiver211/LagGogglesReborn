package com.shiver.laggoggles.client;

import com.shiver.laggoggles.client.gui.GuiTargetResult;
import com.shiver.laggoggles.client.gui.QuickText;
import com.shiver.laggoggles.packet.CPacketTarget;
import com.shiver.laggoggles.packet.SPacketTarget;
import com.shiver.laggoggles.target.TargetBinding;
import com.shiver.laggoggles.target.TargetMonitor;
import com.shiver.laggoggles.target.TargetReport;
import com.shiver.laggoggles.util.Perms;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import java.util.concurrent.TimeUnit;

public final class TargetClient implements IMessageHandler<SPacketTarget, IMessage> {
    private static int sequence;
    public static Session last;

    public static final class Session {
        final int id = ++sequence;
        final long end;
        final QuickText hint = new QuickText(this::hintText);
        public final String name;
        public final boolean measurableRender;
        public TargetReport client, server;
        public String serverError;
        private boolean presented;

        Session(String name, boolean measurableRender, long end) {
            this.name = name;
            this.measurableRender = measurableRender;
            this.end = end;
        }

        long secondsLeft(long now) {
            long nanos = Math.max(0L, end - now);
            return TimeUnit.NANOSECONDS.toSeconds(nanos + TimeUnit.SECONDS.toNanos(1) - 1);
        }

        private String hintText() {
            return client == null ? I18n.format("laggoggles.target.hud", name, secondsLeft(System.nanoTime()))
                    : I18n.format("laggoggles.target.waiting", name);
        }
        public boolean running() { return client == null || (server == null && serverError == null); }
    }

    public static TargetBinding crosshair(Minecraft mc) {
        RayTraceResult hit = mc.objectMouseOver;
        if (hit == null || mc.world == null) return null;
        if (hit.typeOfHit == RayTraceResult.Type.ENTITY && hit.entityHit != null) return TargetBinding.entity(hit.entityHit);
        return hit.typeOfHit == RayTraceResult.Type.BLOCK ? TargetBinding.block(mc.world, hit.getBlockPos()) : null;
    }

    public static String label(TargetBinding t) {
        return t.entity != null ? t.entity.getDisplayName().getUnformattedText() + " #" + t.entity.getEntityId()
                : t.block.getLocalizedName() + " (" + t.pos.getX() + ", " + t.pos.getY() + ", " + t.pos.getZ() + ")";
    }

    public static boolean start(TargetBinding t, int seconds) {
        if (t == null || t.lost(Minecraft.getMinecraft().world) != null || (last != null && last.running())) return false;
        boolean supported = ServerDataPacketHandler.TARGET_MONITOR;
        boolean allowed = supported && ServerDataPacketHandler.PERMISSION.allows(Perms.Permission.START)
                && ServerDataPacketHandler.MAX_SECONDS > 0;
        if (allowed) seconds = Math.min(seconds, ServerDataPacketHandler.MAX_SECONDS);
        last = new Session(label(t), t.entity != null || TileEntityRendererDispatcher.instance.getRenderer(t.tile) != null,
                System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds));
        TargetMonitor.CLIENT.start(t, seconds);
        if (!supported) last.serverError = "laggoggles.target.unavailable";
        else if (!allowed) last.serverError = "No permission";
        else if (!ClientProxy.send(new CPacketTarget(last.id, seconds, t))) last.serverError = "laggoggles.target.unavailable";
        last.hint.show();
        return true;
    }

    static void tick(Minecraft mc) {
        Session s = last;
        if (s == null || s.presented) return;
        if (s.client == null) s.client = TargetMonitor.CLIENT.tick(mc.world);
        if (s.server == null && s.serverError == null && System.nanoTime() - s.end >= TimeUnit.SECONDS.toNanos(15)) {
            s.serverError = "laggoggles.target.timeout";
        }
        if (!s.running()) {
            s.hint.hide();
            s.presented = GuiTargetResult.showCompleted(mc.currentScreen, s, mc::displayGuiScreen);
        }
    }

    public IMessage onMessage(SPacketTarget msg, MessageContext ctx) {
        ClientProxy.receive(ctx, () -> {
            if (last != null && last.id == msg.request) {
                last.server = msg.report;
                last.serverError = msg.error;
            }
        });
        return null;
    }

    static void reset() {
        TargetMonitor.CLIENT.finish("stopped");
        if (last != null) last.hint.hide();
        last = null;
    }
}
