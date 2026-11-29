package com.shiver.laggoggles.client.gui;

import com.shiver.laggoggles.packet.ObjectData;
import com.shiver.laggoggles.profiler.ProfileResult;
import com.shiver.laggoggles.profiler.ScanType;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import org.lwjgl.input.Mouse;

import java.io.IOException;
import java.util.TreeMap;

public class GuiScanResultsWorld extends GuiScreen {
    public final TreeMap<Integer, LagSource> DATA_ID_TO_SOURCE = new TreeMap<>();
    public final TreeMap<LagSource, Integer> DATA_SOURCE_TO_ID = new TreeMap<>();

    private final ProfileResult result;
    private GuiSingleEntities objects;
    private ResultList[] panes;
    private int middle;

    public GuiScanResultsWorld(ProfileResult result) {
        this.result = result;
    }

    @Override
    public void initGui() {
        int half = width / 2;
        middle = (height + 50) / 2;
        objects = new GuiSingleEntities(mc, half, height - 52, 52, height, 0, width, height, result);
        panes = new ResultList[] {
                objects,
                new GuiEntityTypes(mc, width - half, middle - 52, 52, middle, half, width, height, result),
                new GuiEventTypes(
                        mc, width - half, height - middle - 13, middle + 13, height, half, width, height, result)
        };
        addButton(new GuiButton(0, width - 63, 3, 60, 20, I18n.format("laggoggles.result.back")));
    }

    @Override
    public void updateScreen() {
        objects.applyPendingTeleport();
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        for (ResultList pane : panes) {
            pane.drawScreen(mouseX, mouseY, partialTicks);
        }

        boolean fps = result.getType() == ScanType.FPS;
        drawString(
                fontRenderer,
                I18n.format(fps ? "laggoggles.result.title_fps" : "laggoggles.result.title_world"),
                5, 5, 0xFFFFFF);
        drawString(
                fontRenderer,
                I18n.format(fps ? "laggoggles.result.units_fps" : "laggoggles.result.units_world"),
                5, 17, 0xCCCCCC);
        drawString(fontRenderer, I18n.format("laggoggles.result.objects"), 5, 30, 0xFFFFFF);
        drawString(fontRenderer, I18n.format("laggoggles.result.teleport"), 5, 41, 0xAAAAAA);
        drawString(fontRenderer, I18n.format("laggoggles.result.types"), width / 2 + 5, 40, 0xFFFFFF);
        drawString(fontRenderer, I18n.format("laggoggles.result.listeners"), width / 2 + 5, middle + 2, 0xFFFFFF);

        super.drawScreen(mouseX, mouseY, partialTicks);
        for (ResultList pane : panes) {
            pane.drawTooltip(mouseX, mouseY);
        }
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (button.id == 0) {
            GuiProfile.open();
        }
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int x = Mouse.getEventX() * width / mc.displayWidth;
        int y = height - Mouse.getEventY() * height / mc.displayHeight - 1;
        for (ResultList pane : panes) {
            pane.handleMouseInput(x, y);
        }
    }

    public static class LagSource implements Comparable<LagSource> {
        public final long nanos;
        public final ObjectData data;

        public LagSource(long nanos, ObjectData data) {
            this.nanos = nanos;
            this.data = data;
        }

        @Override
        public int compareTo(LagSource other) {
            return Long.compare(other.nanos, nanos);
        }
    }
}
