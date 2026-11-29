package com.shiver.laggoggles.client.gui;

import com.shiver.laggoggles.client.ServerDataPacketHandler;
import com.shiver.laggoggles.packet.ObjectData;
import com.shiver.laggoggles.profiler.ProfileResult;
import com.shiver.laggoggles.profiler.TimingManager.EventTimings.ThreadType;
import com.shiver.laggoggles.util.Calculations;
import com.shiver.laggoggles.util.Perms;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.client.event.RenderGameOverlayEvent;

import java.util.ArrayList;
import java.util.List;

import static com.shiver.laggoggles.client.gui.GuiScanResultsWorld.LagSource;

public class GuiEventTypes extends ResultList {
    private final List<LagSource> rows = new ArrayList<>();

    public GuiEventTypes(Minecraft mc, int width, int height, int top, int bottom, int left,
            int screenWidth, int screenHeight, ProfileResult result) {
        super(mc, width, height, top, bottom, left, 34, screenWidth, screenHeight, result);

        for (LagSource row : result.getLagSources()) {
            if (row.data.type != ObjectData.Type.EVENT_BUS_LISTENER) {
                continue;
            }
            ThreadType thread = thread(row);
            if (fps != (thread == ThreadType.CLIENT)) {
                continue;
            }
            String listener = row.data.getValue(ObjectData.Entry.EVENT_BUS_LISTENER);
            String event = row.data.getValue(ObjectData.Entry.EVENT_BUS_EVENT_CLASS_NAME);
            if (listener.contains(QuickText.class.getName())
                    && event.equals(RenderGameOverlayEvent.Post.class.getName())) {
                continue;
            }
            rows.add(row);
        }
    }

    private boolean restricted() {
        return !fps && !ServerDataPacketHandler.NON_OPS_CAN_SEE_EVENT_SUBSCRIBERS
                && !ServerDataPacketHandler.PERMISSION.allows(Perms.Permission.FULL);
    }

    private static ThreadType thread(LagSource row) {
        return ThreadType.values()[row.data.<Integer>getValue(ObjectData.Entry.EVENT_BUS_THREAD_TYPE)];
    }

    @Override
    protected int getSize() {
        return restricted() ? 1 : rows.size();
    }

    @Override
    protected void drawSlot(int slot, int entryRight, int y, int slotBuffer, Tessellator tessellator) {
        if (restricted()) {
            String notice = I18n.format("laggoggles.result.events_hidden");
            List<String> lines = font.listFormattedStringToWidth(notice, Math.max(1, listWidth - 15));
            for (int i = 0; i < Math.min(3, lines.size()); i++) {
                rowText(lines.get(i), left + 5, y + i * 10, 0xCCCCCC);
            }
            describe(y, notice);
            return;
        }

        LagSource row = rows.get(slot);
        ThreadType thread = thread(row);
        String threadName = I18n.format(thread == ThreadType.CLIENT
                ? "laggoggles.result.thread_client"
                : thread == ThreadType.SERVER
                        ? "laggoggles.result.thread_server"
                        : "laggoggles.result.thread_async");
        String timing = thread == ThreadType.ASYNC
                ? I18n.format("laggoggles.result.no_impact")
                : I18n.format("laggoggles.result.timing", time(row.nanos), percent(row.nanos));
        String listener = row.data.getValue(ObjectData.Entry.EVENT_BUS_LISTENER);
        String event = row.data.getValue(ObjectData.Entry.EVENT_BUS_EVENT_CLASS_NAME);

        rowText(timing + "  " + threadName, left + 5, y, heatColor(Calculations.heatThread(row, result)));
        rowText(listener, left + 5, y + 10, 0xDDDDDD);
        rowText(event, left + 5, y + 20, 0xAAAAAA);
        describe(y, listener, event, timing, threadName);
    }
}
