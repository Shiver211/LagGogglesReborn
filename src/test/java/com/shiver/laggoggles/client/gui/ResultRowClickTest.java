package com.shiver.laggoggles.client.gui;

import com.shiver.laggoggles.packet.ObjectData;

import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

import static com.shiver.laggoggles.client.gui.GuiScanResultsWorld.LagSource;
import static org.junit.jupiter.api.Assertions.*;

class ResultRowClickTest {
    private final ObjectData furnace = new ObjectData(
            0, "Furnace", "TileEntityFurnace", BlockPos.ORIGIN, 100L, ObjectData.Type.TILE_ENTITY);
    private final ObjectData chest = new ObjectData(
            0, "Chest", "TileEntityChest", BlockPos.ORIGIN.up(), 80L, ObjectData.Type.GUI_BLOCK);
    private final GuiSingleEntities.Rows rows = new GuiSingleEntities.Rows();

    ResultRowClickTest() {
        rows.items.add(new LagSource(100L, furnace));
        rows.items.add(new LagSource(80L, chest));
    }

    @Test
    void singleClickSelectsWithoutRequestingTeleport() {
        rows.click(0, false);
        assertTrue(rows.isSelected(0));
        assertNull(rows.takeTeleport());
    }

    @Test
    void doubleClickPreservesOriginalTargetUntilNextUpdateAndConsumesItOnce() {
        rows.click(0, false);
        rows.click(0, true);
        rows.click(1, false);
        assertTrue(rows.isSelected(1));
        assertSame(furnace, rows.takeTeleport());
        assertNull(rows.takeTeleport());
        rows.click(1, true);
        assertSame(chest, rows.takeTeleport());
    }

    @Test
    void clickOutsideRowsDoesNotQueueAnAction() {
        rows.click(-1, true);
        rows.click(2, true);
        assertNull(rows.takeTeleport());
    }
}
