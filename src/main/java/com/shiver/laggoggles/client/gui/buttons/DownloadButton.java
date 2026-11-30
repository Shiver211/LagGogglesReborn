package com.shiver.laggoggles.client.gui.buttons;

import com.shiver.laggoggles.LagGoggles;
import com.shiver.laggoggles.client.ServerDataPacketHandler;
import com.shiver.laggoggles.util.Perms;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.client.config.GuiUtils;

import java.util.ArrayList;
import java.util.List;

public class DownloadButton extends GuiButton {
    private static final ResourceLocation ICON = new ResourceLocation(LagGoggles.MODID_LOWER, "download.png");

    private final GuiScreen parent;

    public DownloadButton(GuiScreen parent, int id, int x, int y) {
        super(id, x, y, 20, 20, "");
        this.parent = parent;
    }

    @Override
    public void drawButton(Minecraft mc, int mouseX, int mouseY, float partialTicks) {
        super.drawButton(mc, mouseX, mouseY, partialTicks);
        if (!visible) {
            return;
        }
        mc.getTextureManager().bindTexture(ICON);
        drawModalRectWithCustomSizedTexture(x + 3, y + 3, 0, 0, 14, 14, 14, 14);
    }

    public void drawTooltip(Minecraft mc, int mouseX, int mouseY) {
        if (!hovered || !visible) {
            return;
        }
        List<String> lines = new ArrayList<>();
        lines.add(I18n.format("laggoggles.download.title"));
        if (!ServerDataPacketHandler.RECEIVED_RESULT) {
            lines.add(I18n.format("laggoggles.download.needs_server"));
        } else if (!enabled) {
            lines.add(I18n.format("laggoggles.server.no_permission"));
        } else if (ServerDataPacketHandler.PERMISSION != Perms.Permission.FULL) {
            lines.add(I18n.format("laggoggles.download.local_range"));
            lines.add(I18n.format("laggoggles.download.cooldown"));
        }
        GuiUtils.drawHoveringText(lines, mouseX, mouseY, parent.width, parent.height, 180, mc.fontRenderer);
    }
}
