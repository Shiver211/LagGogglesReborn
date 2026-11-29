package com.shiver.laggoggles.util;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

import java.util.function.Consumer;
import javax.annotation.Nullable;

public final class RunInServerThread {
    private RunInServerThread() {
    }

    public static void execute(MinecraftServer server, Runnable task) {
        Runnable onServer = () -> {
            // 停服后 addScheduledTask 可能在调用线程直接执行。
            if (server.isCallingFromMinecraftThread() && !server.isServerStopped()) {
                task.run();
            }
        };
        if (server.isCallingFromMinecraftThread()) {
            onServer.run();
        } else {
            server.addScheduledTask(onServer);
        }
    }

    public static void forPlayer(MessageContext ctx, Consumer<EntityPlayerMP> task) {
        NetHandlerPlayServer connection = ctx.getServerHandler();
        MinecraftServer server = connection.player.server;
        execute(server, () -> {
            EntityPlayerMP player = currentPlayer(connection);
            if (player != null) {
                task.accept(player);
            }
        });
    }

    /** 只在服务端主线程调用；同一连接可以在重生时更换玩家实体。 */
    @Nullable
    public static EntityPlayerMP currentPlayer(NetHandlerPlayServer connection) {
        if (connection == null || !connection.getNetworkManager().isChannelOpen()) {
            return null;
        }
        EntityPlayerMP player = connection.player;
        return player.connection == connection
                && player.server.getPlayerList().getPlayerByUUID(player.getUniqueID()) == player
                ? player
                : null;
    }
}
