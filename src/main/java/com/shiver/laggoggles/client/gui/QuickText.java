package com.shiver.laggoggles.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.function.Supplier;

public class QuickText {
    private final Supplier<String> text;
    private boolean showing;

    public QuickText(String text) {
        this(() -> text);
    }

    public QuickText(Supplier<String> text) {
        this.text = text;
    }

    @SubscribeEvent
    public void onDraw(RenderGameOverlayEvent.Post event) {
        if (event.getType() != RenderGameOverlayEvent.ElementType.ALL) {
            return;
        }
        FontRenderer font = Minecraft.getMinecraft().fontRenderer;
        String line = text.get();
        try (HudDrawState ignored = new HudDrawState()) {
            float x = (event.getResolution().getScaledWidth() - font.getStringWidth(line)) / 2f;
            font.drawStringWithShadow(line, x, 5, 0xFFFFFF);
        }
    }

    public void show() {
        if (!showing) {
            showing = true;
            MinecraftForge.EVENT_BUS.register(this);
        }
    }

    public void hide() {
        if (showing) {
            showing = false;
            MinecraftForge.EVENT_BUS.unregister(this);
        }
    }
}
