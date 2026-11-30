package com.shiver.laggoggles.client;

import com.shiver.laggoggles.CommonProxy;
import com.shiver.laggoggles.LagGoggles;
import com.shiver.laggoggles.client.gui.GuiProfile;
import com.shiver.laggoggles.client.gui.KeyHandler;
import com.shiver.laggoggles.client.gui.LagOverlayGui;
import com.shiver.laggoggles.packet.CPacketRequestServerData;
import com.shiver.laggoggles.profiler.ProfileManager;
import com.shiver.laggoggles.util.RunInClientThread;
import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.network.NetworkManager;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;
import net.minecraftforge.fml.common.network.handshake.NetworkDispatcher;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import org.lwjgl.input.Keyboard;

import java.io.File;

public class ClientProxy extends CommonProxy {
    private static final int MAX_PROBES = 3;
    private static final int PROBE_INTERVAL_TICKS = 20;

    private static NetworkManager connection;
    private static boolean serverAdvertised;

    private int probes;
    private int probeDelay;

    @Override
    public void preinit(FMLPreInitializationEvent event) {
        super.preinit(event);
        ClientConfig.load(new File(event.getModConfigurationDirectory(), LagGoggles.MODID + "-client.cfg"));
    }

    @Override
    public void postinit(FMLPostInitializationEvent event) {
        super.postinit(event);
        // options.txt indexes the binding by its original description, not by the displayed translation.
        ClientRegistry.registerKeyBinding(new KeyHandler(
                "Profile GUI",
                Keyboard.KEY_INSERT,
                LagGoggles.MODID,
                GuiProfile::open));
        MinecraftForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent
    public void onLogin(FMLNetworkEvent.ClientConnectedToServerEvent event) {
        NetworkManager manager = event.getManager();
        NetworkDispatcher dispatcher = NetworkDispatcher.get(manager);
        boolean supported = event.isLocal()
                || (dispatcher != null && dispatcher.getModList().containsKey(LagGoggles.MODID_LOWER));
        new RunInClientThread(() -> {
            if (!manager.isChannelOpen()) {
                return;
            }
            resetSession();
            connection = manager;
            serverAdvertised = supported;
        });
    }

    @SubscribeEvent
    public void onDisconnect(FMLNetworkEvent.ClientDisconnectionFromServerEvent event) {
        NetworkManager manager = event.getManager();
        new RunInClientThread(() -> {
            if (connection == manager) {
                resetSession();
            }
        });
    }

    private void resetSession() {
        connection = null;
        serverAdvertised = false;
        probes = 0;
        probeDelay = 0;
        TargetClient.reset();
        GuiProfile.reset();
        ProfileManager.resetClient();
        ServerDataPacketHandler.reset();
        ScanResultHandler.reset();
        LagOverlayGui.destroy();
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (event.phase != TickEvent.Phase.END
                || !hasPlayConnection(mc.getConnection())
                || mc.player == null) {
            return;
        }
        GuiProfile.updateCountdowns();
        TargetClient.tick(mc);
        if (!isWaitingForServer() || probeDelay-- > 0) {
            return;
        }
        if (probes == MAX_PROBES) {
            serverAdvertised = false;
        } else {
            ++probes;
            probeDelay = PROBE_INTERVAL_TICKS - 1;
            NETWORK_WRAPPER.sendToServer(new CPacketRequestServerData());
        }
        GuiProfile.update();
    }

    public static boolean isWaitingForServer() {
        return serverAdvertised && !ServerDataPacketHandler.RECEIVED_RESULT;
    }

    public static boolean send(IMessage message) {
        if (!ServerDataPacketHandler.RECEIVED_RESULT
                || !hasPlayConnection(Minecraft.getMinecraft().getConnection())) {
            return false;
        }
        NETWORK_WRAPPER.sendToServer(message);
        return true;
    }

    private static boolean hasPlayConnection(NetHandlerPlayClient handler) {
        return handler != null && connection == handler.getNetworkManager() && connection.isChannelOpen();
    }

    static void receive(MessageContext context, Runnable apply) {
        NetHandlerPlayClient sender = context.getClientHandler();
        new RunInClientThread(() -> {
            if (sender == Minecraft.getMinecraft().getConnection() && hasPlayConnection(sender)) {
                apply.run();
            }
        });
    }
}
