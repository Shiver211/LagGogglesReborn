package com.shiver.laggoggles.server;

import com.shiver.laggoggles.CommonProxy;
import com.shiver.laggoggles.packet.CPacketTarget;
import com.shiver.laggoggles.packet.SPacketTarget;
import com.shiver.laggoggles.target.TargetBinding;
import com.shiver.laggoggles.target.TargetMonitor;
import com.shiver.laggoggles.target.TargetReport;
import com.shiver.laggoggles.util.Perms;
import com.shiver.laggoggles.util.RunInServerThread;
import net.minecraft.block.Block;
import net.minecraft.command.CommandException;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

public final class TargetServer implements IMessageHandler<CPacketTarget, IMessage> {
    private static NetHandlerPlayServer owner;
    private static int request;
    private static TargetBinding selected;

    static boolean running() { return TargetMonitor.SERVER.running(); }

    public IMessage onMessage(CPacketTarget msg, MessageContext ctx) {
        RunInServerThread.forPlayer(ctx, player -> {
            try {
                ServerProfiling.checkStart(player, msg.seconds);
                TargetBinding target = resolve(player, msg);
                if (target == null) throw new CommandException("laggoggles.target.invalid");
                TargetMonitor.SERVER.start(target, msg.seconds);
                owner = player.connection;
                selected = target;
                request = msg.request;
                ServerProfiling.markStart(player, System.nanoTime());
            } catch (CommandException e) {
                CommonProxy.sendTo(new SPacketTarget(msg.request, e.getMessage(), null), player);
            }
        });
        return null;
    }

    private static TargetBinding resolve(EntityPlayerMP p, CPacketTarget msg) {
        WorldServer w = p.getServerWorld();
        if (p.dimension != msg.dimension) return null;
        Entity entity = msg.entity == null ? null : w.getEntityFromUuid(msg.entity);
        if (msg.entity != null && (entity == null || entity.isDead)) return null;
        Vec3d eye = p.getPositionEyes(1);
        Vec3d point;
        if (entity != null) {
            net.minecraft.util.math.AxisAlignedBB box = entity.getEntityBoundingBox();
            point = new Vec3d(Math.max(box.minX, Math.min(box.maxX, eye.x)),
                    Math.max(box.minY, Math.min(box.maxY, eye.y)), Math.max(box.minZ, Math.min(box.maxZ, eye.z)));
        } else point = new Vec3d(msg.pos).add(0.5, 0.5, 0.5);
        // The menu locks a previous hit. Allow small movement, without trusting arbitrary remote coordinates.
        double reach = p.interactionManager.getBlockReachDistance() + 2;
        if (eye.squareDistanceTo(point) > reach * reach) return null;
        TargetBinding t = entity == null ? TargetBinding.block(w, msg.pos) : TargetBinding.entity(entity);
        return t != null && (entity != null || Block.getIdFromBlock(t.block) == msg.blockId) && inRange(p, t) ? t : null;
    }

    private static boolean inRange(EntityPlayerMP p, TargetBinding t) {
        if (Perms.getPermission(p) == Perms.Permission.FULL) return true;
        return t.entity == null ? Perms.checkRange(p, t.pos.getX(), t.pos.getY(), t.pos.getZ())
                : Perms.checkRange(p, t.entity.posX, t.entity.posY, t.entity.posZ);
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || owner == null) return;
        EntityPlayerMP player = RunInServerThread.currentPlayer(owner);
        if (player == null) { reset(); return; }
        if (!Perms.hasPermission(player, Perms.Permission.START)) {
            CommonProxy.sendTo(new SPacketTarget(request, "No permission", null), player);
            reset(); return;
        }
        TargetReport report = selected.world == player.world && !inRange(player, selected)
                ? TargetMonitor.SERVER.finish("range") : TargetMonitor.SERVER.tick(player.world);
        if (report != null) {
            CommonProxy.sendTo(new SPacketTarget(request, null, report), player);
            reset();
        }
    }

    public static void reset() {
        TargetMonitor.SERVER.finish("stopped");
        owner = null;
        selected = null;
    }
}
