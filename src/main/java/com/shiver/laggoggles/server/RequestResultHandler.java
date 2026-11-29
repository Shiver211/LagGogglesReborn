package com.shiver.laggoggles.server;

import com.shiver.laggoggles.CommonProxy;
import com.shiver.laggoggles.packet.CPacketRequestResult;
import com.shiver.laggoggles.packet.SPacketMessage;
import com.shiver.laggoggles.util.RunInServerThread;
import net.minecraft.command.CommandException;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

public class RequestResultHandler implements IMessageHandler<CPacketRequestResult, IMessage> {
    @Override
    public IMessage onMessage(CPacketRequestResult message, MessageContext ctx) {
        RunInServerThread.forPlayer(ctx, player -> {
            try {
                CommonProxy.sendTo(ServerProfiling.requestResult(player), player);
            } catch (CommandException e) {
                CommonProxy.sendTo(new SPacketMessage(e.getMessage()), player);
            }
        });
        return null;
    }
}
