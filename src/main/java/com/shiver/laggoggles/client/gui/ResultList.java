package com.shiver.laggoggles.client.gui;

import com.shiver.laggoggles.profiler.ProfileResult;
import com.shiver.laggoggles.profiler.ScanType;
import com.shiver.laggoggles.util.Calculations;
import com.shiver.laggoggles.util.Graphical;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.fml.client.GuiScrollingList;

import java.util.Arrays;
import java.util.List;

abstract class ResultList extends GuiScrollingList {
    final ProfileResult result;
    final FontRenderer font;
    final boolean fps;
    private List<String> tooltip;

    ResultList(Minecraft mc, int width, int height, int top, int bottom, int left, int rowHeight,
            int screenWidth, int screenHeight, ProfileResult result) {
        super(mc, width, height, top, bottom, left, rowHeight, screenWidth, screenHeight);
        this.result = result;
        this.font = mc.fontRenderer;
        fps = result.getType() == ScanType.FPS;
    }

    @Override
    protected void drawBackground() {
    }

    @Override
    protected void elementClicked(int slot, boolean doubleClick) {
    }

    @Override
    protected boolean isSelected(int slot) {
        return false;
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        tooltip = null;
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    void drawTooltip(int x, int y) {
        if (tooltip != null) {
            ResultTooltip.draw(tooltip, x, y, screenWidth, screenHeight, font);
        }
    }

    void describe(int slotTop, String... lines) {
        if (mouseX >= left && mouseX < right && mouseY >= top && mouseY < bottom
                && mouseY >= slotTop && mouseY < slotTop + slotHeight - 1) {
            tooltip = Arrays.asList(lines);
        }
    }

    void rowText(String text, int x, int y, int color) {
        int available = right - x - 10;
        if (available > 0) {
            font.drawStringWithShadow(font.trimStringToWidth(text, available), x, y, color);
        }
    }

    String time(long nanos) {
        return fps
                ? Calculations.NFStringSimple(nanos, result.getTotalFrames())
                : Calculations.muPerTickString(nanos, result);
    }

    String percent(long nanos) {
        return fps ? Calculations.nfPercent(nanos, result) : Calculations.tickPercent(nanos, result);
    }

    int color(long nanos) {
        return heatColor(fps ? Calculations.heatNF(nanos, result) : Calculations.heat(nanos, result));
    }

    static int heatColor(double heat) {
        return Graphical.RGBtoInt(Graphical.heatToColor(MathHelper.clamp(heat, 0, 100)));
    }
}
