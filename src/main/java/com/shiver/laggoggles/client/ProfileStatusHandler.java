package com.shiver.laggoggles.client;

import com.shiver.laggoggles.client.gui.GuiProfile;
import com.shiver.laggoggles.packet.SPacketProfileStatus;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

public class ProfileStatusHandler implements IMessageHandler<SPacketProfileStatus, IMessage> {
    @Override
    public IMessage onMessage(SPacketProfileStatus message, MessageContext context) {
        ClientProxy.receive(context, () -> {
            GuiProfile.PROFILING_PLAYER = message.isProfiling ? message.issuedBy : null;
            GuiProfile.PROFILE_END_TIME = System.currentTimeMillis()
                    + (message.isProfiling ? message.length * 1000L : 0L);
            GuiProfile.onServerReply();
        });
        return null;
    }
}
