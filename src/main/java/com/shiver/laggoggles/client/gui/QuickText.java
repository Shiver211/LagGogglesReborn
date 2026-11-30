package com.shiver.laggoggles.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public class QuickText {
    private final Supplier<String> text;
    private static final List<QuickText> visible = new ArrayList<>();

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
        String line = font.trimStringToWidth(text.get(), event.getResolution().getScaledWidth() - 8);
        try (HudDrawState ignored = new HudDrawState()) {
            float x = (event.getResolution().getScaledWidth() - font.getStringWidth(line)) / 2f;
            font.drawStringWithShadow(line, x, rowY(visible.indexOf(this), font), 0xFFFFFF);
        }
    }

    private static int rowY(int row, FontRenderer font) {
        return 5 + row * (font.FONT_HEIGHT + 2);
    }

    static int nextRowY(FontRenderer font) {
        return rowY(visible.size(), font);
    }

    public void show() {
        if (!visible.contains(this)) {
            visible.add(this);
            MinecraftForge.EVENT_BUS.register(this);
        }
    }

    public void hide() {
        if (visible.remove(this)) {
            MinecraftForge.EVENT_BUS.unregister(this);
        }
    }
}
