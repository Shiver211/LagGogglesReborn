package com.shiver.laggoggles;

import com.shiver.laggoggles.client.TargetClient;
import com.shiver.laggoggles.client.MessagePacketHandler;
import com.shiver.laggoggles.client.ProfileStatusHandler;
import com.shiver.laggoggles.client.ScanResultHandler;
import com.shiver.laggoggles.client.ServerDataPacketHandler;
import com.shiver.laggoggles.command.LagGogglesCommand;
import com.shiver.laggoggles.packet.*;
import com.shiver.laggoggles.profiler.ProfileResult;
import com.shiver.laggoggles.server.*;
import com.shiver.laggoggles.util.Perms;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerStartingEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

public class CommonProxy {
    public static final SimpleNetworkWrapper NETWORK_WRAPPER =
            NetworkRegistry.INSTANCE.newSimpleChannel(LagGoggles.MODID);

    public void preinit(FMLPreInitializationEvent event) {}

    public void init(FMLInitializationEvent event) {}

    public void postinit(FMLPostInitializationEvent event) {
        if (FMLCommonHandler.instance().getSide() == Side.CLIENT) {
            ClientHandlers.register();
        } else {
            // 专服仍需要编码 S->C 的包，但不加载实际的客户端处理器。
            registerClientbound((message, ctx) -> null, SPacketScanResult.class, 0);
            registerClientbound((message, ctx) -> null, SPacketProfileStatus.class, 1);
            registerClientbound((message, ctx) -> null, SPacketServerData.class, 2);
            registerClientbound((message, ctx) -> null, SPacketMessage.class, 4);
            registerClientbound((message, ctx) -> null, SPacketTarget.class, 10);
        }

        RequestDataHandler requestData = new RequestDataHandler();
        NETWORK_WRAPPER.registerMessage(requestData, CPacketRequestServerData.class, 3, Side.SERVER);
        NETWORK_WRAPPER.registerMessage(new ScanRequestHandler(), CPacketRequestScan.class, 5, Side.SERVER);
        NETWORK_WRAPPER.registerMessage(
                new TeleportRequestHandler(), CPacketRequestEntityTeleport.class, 6, Side.SERVER);
        NETWORK_WRAPPER.registerMessage(
                new TeleportToTileEntityRequestHandler(), CPacketRequestTileEntityTeleport.class, 7, Side.SERVER);
        NETWORK_WRAPPER.registerMessage(new RequestResultHandler(), CPacketRequestResult.class, 8, Side.SERVER);
        TargetServer target = new TargetServer();
        NETWORK_WRAPPER.registerMessage(target, CPacketTarget.class, 9, Side.SERVER);
        MinecraftForge.EVENT_BUS.register(target);
        MinecraftForge.EVENT_BUS.register(requestData);
    }

    private static <M extends IMessage> void registerClientbound(
            IMessageHandler<M, ? extends IMessage> handler, Class<M> message, int id) {
        NETWORK_WRAPPER.registerMessage(handler, message, id, Side.CLIENT);
    }

    @SideOnly(Side.CLIENT)
    private static class ClientHandlers {
        private static void register() {
            registerClientbound(new ScanResultHandler(), SPacketScanResult.class, 0);
            registerClientbound(new ProfileStatusHandler(), SPacketProfileStatus.class, 1);
            registerClientbound(new ServerDataPacketHandler(), SPacketServerData.class, 2);
            registerClientbound(new MessagePacketHandler(), SPacketMessage.class, 4);
            registerClientbound(new TargetClient(), SPacketTarget.class, 10);
        }
    }

    public static void sendTo(IMessage message, EntityPlayerMP player) {
        NETWORK_WRAPPER.sendTo(message, player);
    }

    /** 在服务端主线程过滤并发送已完成的 WORLD 结果。 */
    public static void sendTo(ProfileResult result, EntityPlayerMP player) {
        if (!Perms.hasPermission(player, Perms.Permission.GET)) {
            sendTo(new SPacketMessage("No permission"), player);
            return;
        }
        for (SPacketScanResult packet : Perms.getResultFor(player, result).createPackets(player)) {
            sendTo(packet, player);
        }
    }

    public void serverStartingEvent(FMLServerStartingEvent event) {
        event.registerServerCommand(new LagGogglesCommand());
    }

    public void serverStopped() {
        TargetServer.reset();
        ServerProfiling.reset();
        RequestDataHandler.clearPlayers();
    }
}
