package com.shiver.laggoggles;

import com.shiver.laggoggles.profiler.ProfileManager;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.SidedProxy;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerStartingEvent;
import net.minecraftforge.fml.common.event.FMLServerStoppedEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@Mod(
        modid = Main.MODID_LOWER,
        name = Tags.MOD_NAME,
        version = Tags.VERSION,
        acceptableRemoteVersions = "*",
        guiFactory = "com.shiver.laggoggles.client.gui.GuiInGameConfigFactory"
)
public final class Main {
    // Old integrations, channel names and configuration paths depend on these identifiers.
    public static final String MODID = "LagGoggles";
    public static final String MODID_LOWER = "laggoggles";
    public static final String VERSION = Tags.VERSION;
    public static final Logger LOGGER = LogManager.getLogger("LagGoggles Reborn");

    @SidedProxy(
            modId = MODID_LOWER,
            clientSide = "com.shiver.laggoggles.client.ClientProxy",
            serverSide = "com.shiver.laggoggles.CommonProxy"
    )
    public static CommonProxy proxy;

    @Mod.EventHandler
    public void preinit(FMLPreInitializationEvent event) {
        proxy.preinit(event);
    }

    @Mod.EventHandler
    public void postinit(FMLPostInitializationEvent event) {
        proxy.postinit(event);
        LOGGER.info("LagGoggles Reborn {} initialized", VERSION);
    }

    @Mod.EventHandler
    public void start(FMLServerStartingEvent event) {
        proxy.serverStartingEvent(event);
    }

    @Mod.EventHandler
    public void stop(FMLServerStoppedEvent event) {
        proxy.serverStopped();
        ProfileManager.resetWorld();
    }
}
