package com.shiver.laggoggles.util;

import com.shiver.laggoggles.profiler.TimingManager.EventTimings.ThreadType;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.relauncher.SideOnly;

public final class ThreadChecker {
    private ThreadChecker() {
    }

    public static ThreadType getThreadType() {
        FMLCommonHandler fml = FMLCommonHandler.instance();
        MinecraftServer server = fml.getMinecraftServerInstance();
        if (server != null && server.isCallingFromMinecraftThread()) {
            return ThreadType.SERVER;
        }
        return fml.getSide().isClient() && onClientThread() ? ThreadType.CLIENT : ThreadType.ASYNC;
    }

    @SideOnly(net.minecraftforge.fml.relauncher.Side.CLIENT)
    private static boolean onClientThread() {
        return Minecraft.getMinecraft().isCallingFromMinecraftThread();
    }
}
