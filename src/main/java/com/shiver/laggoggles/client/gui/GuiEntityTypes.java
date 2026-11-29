package com.shiver.laggoggles.client.gui;

import com.shiver.laggoggles.profiler.ProfileResult;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.resources.I18n;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.shiver.laggoggles.client.gui.GuiScanResultsWorld.LagSource;

public class GuiEntityTypes extends ResultList {
    private final List<Map.Entry<String, Long>> rows;

    public GuiEntityTypes(Minecraft mc, int width, int height, int top, int bottom, int left,
            int screenWidth, int screenHeight, ProfileResult result) {
        super(mc, width, height, top, bottom, left, 25, screenWidth, screenHeight, result);

        Map<String, Long> totals = new HashMap<>();
        for (LagSource row : result.getLagSources()) {
            String type = GuiSingleEntities.className(row.data, fps);
            if (type != null) {
                totals.merge(type, row.nanos, Long::sum);
            }
        }
        rows = new ArrayList<>(totals.entrySet());
        rows.sort(Map.Entry.<String, Long>comparingByValue(Comparator.reverseOrder())
                .thenComparing(Map.Entry.comparingByKey()));
    }

    @Override
    protected int getSize() {
        return rows.size();
    }

    @Override
    protected void drawSlot(int slot, int entryRight, int y, int slotBuffer, Tessellator tessellator) {
        Map.Entry<String, Long> row = rows.get(slot);
        String type = row.getKey();
        long nanos = row.getValue();
        String timing = I18n.format("laggoggles.result.timing", time(nanos), percent(nanos));

        rowText(type.substring(type.lastIndexOf('.') + 1), left + 5, y, color(nanos));
        rowText(timing, left + 5, y + 11, 0xCCCCCC);
        describe(y, type, timing);
    }
}
