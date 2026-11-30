package com.shiver.laggoggles.client;

import com.shiver.laggoggles.client.gui.GuiProfile;
import com.shiver.laggoggles.packet.SPacketServerData;
import com.shiver.laggoggles.util.Perms;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

public class ServerDataPacketHandler implements IMessageHandler<SPacketServerData, IMessage> {
    public static Perms.Permission PERMISSION = Perms.Permission.NONE;
    public static boolean SERVER_HAS_RESULT;
    public static int MAX_SECONDS = Integer.MAX_VALUE;
    public static boolean RECEIVED_RESULT;
    public static boolean TARGET_MONITOR;
    public static boolean NON_OPS_CAN_SEE_EVENT_SUBSCRIBERS;

    static void reset() {
        PERMISSION = Perms.Permission.NONE;
        SERVER_HAS_RESULT = false;
        MAX_SECONDS = Integer.MAX_VALUE;
        RECEIVED_RESULT = false;
        TARGET_MONITOR = false;
        NON_OPS_CAN_SEE_EVENT_SUBSCRIBERS = false;
    }

    @Override
    public IMessage onMessage(SPacketServerData message, MessageContext context) {
        ClientProxy.receive(context, () -> {
            SERVER_HAS_RESULT = message.hasResult;
            PERMISSION = message.permission;
            MAX_SECONDS = PERMISSION == Perms.Permission.FULL ? Integer.MAX_VALUE : message.maxProfileTime;
            NON_OPS_CAN_SEE_EVENT_SUBSCRIBERS = message.canSeeEventSubScribers;
            RECEIVED_RESULT = true;
            TARGET_MONITOR = message.targetMonitor;
            GuiProfile.update();
        });
        return null;
    }
}
