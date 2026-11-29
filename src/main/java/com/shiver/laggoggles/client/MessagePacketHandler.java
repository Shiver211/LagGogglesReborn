package com.shiver.laggoggles.client;

import com.shiver.laggoggles.client.gui.GuiProfile;
import com.shiver.laggoggles.packet.SPacketMessage;
import net.minecraft.client.Minecraft;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

public class MessagePacketHandler implements IMessageHandler<SPacketMessage, IMessage> {
    @Override
    public IMessage onMessage(SPacketMessage message, MessageContext context) {
        ClientProxy.receive(context, () -> {
            GuiProfile.MESSAGE = message;
            GuiProfile.MESSAGE_END_TIME = System.currentTimeMillis() + message.seconds * 1000L;
            GuiProfile.onServerReply();
            String text = ClientText.serverMessage(message.message);
            Minecraft.getMinecraft().ingameGUI.getChatGUI()
                    .printChatMessage(new TextComponentString(TextFormatting.RED + text));
        });
        return null;
    }
}
