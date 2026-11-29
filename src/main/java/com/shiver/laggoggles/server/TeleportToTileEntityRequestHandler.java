package com.shiver.laggoggles.server;

import com.shiver.laggoggles.packet.CPacketRequestTileEntityTeleport;
import com.shiver.laggoggles.util.Teleport;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

public class TeleportToTileEntityRequestHandler implements IMessageHandler<CPacketRequestTileEntityTeleport, IMessage> {
    @Override
    public IMessage onMessage(CPacketRequestTileEntityTeleport message, MessageContext ctx) {
        TeleportRequestHandler.withPermission(ctx, player ->
                Teleport.teleportPlayer(player, message.dim, message.x, message.y, message.z));
        return null;
    }
}
