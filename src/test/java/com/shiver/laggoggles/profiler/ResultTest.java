package com.shiver.laggoggles.profiler;

import com.shiver.laggoggles.packet.ObjectData;
import com.shiver.laggoggles.packet.SPacketScanResult;
import com.shiver.laggoggles.util.Side;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ResultTest {
    private static ProfileResult result(int size) {
        ProfileResult r = new ProfileResult(12, 1_000_000_012L, 20, Side.DEDICATED_SERVER, ScanType.WORLD);
        for (int i = 0; i < size; i++) {
            r.addData(new ObjectData(0, "test", "Entity", new UUID(0, i), i + 1, ObjectData.Type.ENTITY));
        }
        return r;
    }

    @Test
    void exactGroupsAndEmptyResultsAlwaysHaveATerminalPacket() {
        for (int count : new int[]{0, 1, 49, 50, 51, 99, 100, 101}) {
            ProfileResult r = result(count);
            List<SPacketScanResult> packets = r.createPackets(null);
            assertEquals(Math.max(1, (count + 49) / 50), packets.size());
            List<ObjectData> joined = new ArrayList<>();
            for (int i = 0; i < packets.size(); i++) {
                SPacketScanResult packet = packets.get(i);
                assertEquals(i + 1 < packets.size(), packet.hasMore);
                assertEquals(20, packet.tickCount);
                assertTrue(packet.DATA.size() <= 50);
                joined.addAll(packet.DATA);
            }
            assertEquals(r.getData(), joined);
        }
    }

    @Test
    void emptyAndPausedProfilesUseRealZeroRates() {
        ProfileResult r = new ProfileResult(100, 100, 0, Side.CLIENT_WITHOUT_SERVER, ScanType.FPS);
        assertEquals(0L, r.getTickCount());
        assertEquals(0d, r.getTPS());
        assertEquals(0d, r.getFPS());
        assertEquals(0d, r.getNanoPerFrame());

        ProfileResult f = new ProfileResult(3, 2_000_000_003L, 0, Side.CLIENT_WITHOUT_SERVER, ScanType.FPS);
        f.setFrames(6);
        assertEquals(3d, f.getFPS());
        assertEquals(6, f.copyStatsOnly().getTotalFrames());
        assertEquals(20d, result(0).getTPS());
    }

    @Test
    void filteringDoesNotMutateThePublishedResult() {
        ProfileResult original = result(2);
        original.lock();
        ProfileResult filtered = original.copy();
        assertThrows(IllegalStateException.class, () -> original.removeData(original.getData().get(0)));
        assertThrows(UnsupportedOperationException.class, () -> original.getData().clear());
        filtered.removeData(filtered.getData().get(0));
        assertEquals(2, original.getData().size());
        assertEquals(1, filtered.getData().size());
        assertTrue(original.copyStatsOnly().getData().isEmpty());
    }
}
