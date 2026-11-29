package com.shiver.laggoggles.util;

import net.minecraft.client.Minecraft;

public final class RunInClientThread {
    public RunInClientThread(Runnable task) {
        Minecraft.getMinecraft().addScheduledTask(task);
    }
}
