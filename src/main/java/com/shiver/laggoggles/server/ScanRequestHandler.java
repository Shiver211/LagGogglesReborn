package com.shiver.laggoggles.server;

import com.shiver.laggoggles.CommonProxy;
import com.shiver.laggoggles.packet.CPacketRequestScan;
import com.shiver.laggoggles.packet.SPacketMessage;
import com.shiver.laggoggles.util.RunInServerThread;
import net.minecraft.command.CommandException;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

public class ScanRequestHandler implements IMessageHandler<CPacketRequestScan, IMessage> {
    @Override
    public IMessage onMessage(CPacketRequestScan request, MessageContext ctx) {
        RunInServerThread.forPlayer(ctx, player -> {
            RequestDataHandler.track(player);
            try {
                ServerProfiling.start(player.server, player, request.length, true);
            } catch (CommandException e) {
                CommonProxy.sendTo(new SPacketMessage(e.getMessage()), player);
            }
        });
        return null;
    }
}
