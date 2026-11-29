package com.shiver.laggoggles.client.gui;

import com.shiver.laggoggles.client.ClientProxy;
import com.shiver.laggoggles.client.ClientText;
import com.shiver.laggoggles.client.ServerDataPacketHandler;
import com.shiver.laggoggles.packet.CPacketRequestEntityTeleport;
import com.shiver.laggoggles.packet.CPacketRequestTileEntityTeleport;
import com.shiver.laggoggles.packet.ObjectData;
import com.shiver.laggoggles.profiler.ProfileResult;
import com.shiver.laggoggles.util.Perms;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.text.TextComponentTranslation;

import java.util.ArrayList;
import java.util.List;

import static com.shiver.laggoggles.client.gui.GuiScanResultsWorld.LagSource;

public class GuiSingleEntities extends ResultList {
    private final Rows rows = new Rows();

    static final class Rows {
        final List<LagSource> items = new ArrayList<>();
        private int selected = -1;
        private ObjectData pendingTeleport;

        void click(int slot, boolean doubleClick) {
            if (slot < 0 || slot >= items.size()) {
                return;
            }
            selected = slot;
            // Forge calls elementClicked while drawing. Do not send packets or close the screen here.
            if (doubleClick) {
                pendingTeleport = items.get(slot).data;
            }
        }

        boolean isSelected(int slot) {
            return selected == slot;
        }

        ObjectData takeTeleport() {
            ObjectData target = pendingTeleport;
            pendingTeleport = null;
            return target;
        }
    }

    public GuiSingleEntities(Minecraft mc, int width, int height, int top, int bottom, int left,
            int screenWidth, int screenHeight, ProfileResult result) {
        super(mc, width, height, top, bottom, left, 25, screenWidth, screenHeight, result);
        for (LagSource row : result.getLagSources()) {
            if (className(row.data, fps) != null) {
                rows.items.add(row);
            }
        }
    }

    static String className(ObjectData data, boolean fps) {
        switch (data.type) {
            case ENTITY:
                return fps ? null : data.getValue(ObjectData.Entry.ENTITY_CLASS_NAME);
            case GUI_ENTITY:
                return fps ? data.getValue(ObjectData.Entry.ENTITY_CLASS_NAME) : null;
            case TILE_ENTITY:
            case BLOCK:
                return fps ? null : data.getValue(ObjectData.Entry.BLOCK_CLASS_NAME);
            case GUI_BLOCK:
                return fps ? data.getValue(ObjectData.Entry.BLOCK_CLASS_NAME) : null;
            default:
                return null;
        }
    }

    @Override
    protected int getSize() {
        return rows.items.size();
    }

    @Override
    protected boolean isSelected(int slot) {
        return rows.isSelected(slot);
    }

    @Override
    protected void elementClicked(int slot, boolean doubleClick) {
        rows.click(slot, doubleClick);
    }

    void applyPendingTeleport() {
        ObjectData data = rows.takeTeleport();
        if (data == null) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.player == null) {
            return;
        }
        if (!ServerDataPacketHandler.RECEIVED_RESULT) {
            mc.player.sendMessage(new TextComponentTranslation("laggoggles.download.needs_server"));
            return;
        }
        if (!ServerDataPacketHandler.PERMISSION.allows(Perms.Permission.FULL)) {
            mc.player.sendMessage(new TextComponentTranslation("laggoggles.server.no_permission"));
            return;
        }

        boolean sent;
        switch (data.type) {
            case ENTITY:
            case GUI_ENTITY:
                sent = ClientProxy.send(
                        new CPacketRequestEntityTeleport(data.getValue(ObjectData.Entry.ENTITY_UUID)));
                break;
            default:
                sent = ClientProxy.send(new CPacketRequestTileEntityTeleport(data));
                break;
        }
        if (sent) {
            mc.displayGuiScreen(null);
        }
    }

    @Override
    protected void drawSlot(int slot, int entryRight, int y, int slotBuffer, Tessellator tessellator) {
        LagSource row = rows.items.get(slot);
        String name = ClientText.objectName(row.data);
        String type = className(row.data, fps);
        String timing = I18n.format("laggoggles.result.timing", time(row.nanos), percent(row.nanos));

        rowText(name, left + 5, y, color(row.nanos));
        rowText(timing, left + 5, y + 11, 0xCCCCCC);
        describe(y, name, type, timing);
    }
}
