package com.shiver.laggoggles.server;

import com.shiver.laggoggles.CommonProxy;
import com.shiver.laggoggles.packet.CPacketRequestEntityTeleport;
import com.shiver.laggoggles.packet.SPacketMessage;
import com.shiver.laggoggles.util.Perms;
import com.shiver.laggoggles.util.RunInServerThread;
import com.shiver.laggoggles.util.Teleport;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

import java.util.function.Consumer;

public class TeleportRequestHandler implements IMessageHandler<CPacketRequestEntityTeleport, IMessage> {
    @Override
    public IMessage onMessage(CPacketRequestEntityTeleport message, MessageContext ctx) {
        withPermission(ctx, player -> {
            Entity entity = player.server.getEntityFromUuid(message.uuid);
            if (entity == null || entity.isDead) {
                player.sendMessage(new TextComponentString(TextFormatting.RED + "This entity no longer exists!"));
                return;
            }
            Teleport.teleportPlayer(player, entity.dimension, entity.posX, entity.posY, entity.posZ);
        });
        return null;
    }

    static void withPermission(MessageContext ctx, Consumer<EntityPlayerMP> action) {
        RunInServerThread.forPlayer(ctx, player -> {
            if (Perms.hasPermission(player, Perms.Permission.FULL)) {
                action.accept(player);
            } else {
                CommonProxy.sendTo(new SPacketMessage("No permission"), player);
            }
        });
    }
}
