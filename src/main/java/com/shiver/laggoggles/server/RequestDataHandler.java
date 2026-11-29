package com.shiver.laggoggles.server;

import com.shiver.laggoggles.CommonProxy;
import com.shiver.laggoggles.packet.CPacketRequestServerData;
import com.shiver.laggoggles.packet.SPacketServerData;
import com.shiver.laggoggles.util.RunInServerThread;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;

public class RequestDataHandler implements IMessageHandler<CPacketRequestServerData, IMessage> {
    private static final Set<NetHandlerPlayServer> CLIENTS = new HashSet<>();

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.player instanceof EntityPlayerMP) {
            CLIENTS.remove(((EntityPlayerMP) event.player).connection);
        }
    }

    @Override
    public IMessage onMessage(CPacketRequestServerData message, MessageContext ctx) {
        RunInServerThread.forPlayer(ctx, player -> {
            track(player);
            CommonProxy.sendTo(new SPacketServerData(player), player);
            ServerProfiling.sendActiveStatus(player);
        });
        return null;
    }

    static void track(EntityPlayerMP player) {
        CLIENTS.add(player.connection);
    }

    static void forEachClient(MinecraftServer server, Consumer<EntityPlayerMP> action) {
        for (EntityPlayerMP player : server.getPlayerList().getPlayers()) {
            if (CLIENTS.contains(player.connection)
                    && RunInServerThread.currentPlayer(player.connection) == player) {
                action.accept(player);
            }
        }
    }

    public static void clearPlayers() {
        CLIENTS.clear();
    }
}
