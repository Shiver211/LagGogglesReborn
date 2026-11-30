package com.shiver.laggoggles.packet;

import com.shiver.laggoggles.target.TargetReport;
import com.shiver.laggoggles.util.Perms;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import org.junit.jupiter.api.Test;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class TargetWireTest {
    private static <T extends IMessage> T copy(T source, T decoded) {
        ByteBuf buf = Unpooled.buffer();
        try {
            source.toBytes(buf); decoded.fromBytes(buf); assertFalse(buf.isReadable()); return decoded;
        } finally { buf.release(); }
    }
    @Test void oldAndNewServersAdvertiseDifferentCapabilities() {
        SPacketServerData s = new SPacketServerData(); s.permission = Perms.Permission.START;
        assertFalse(copy(s, new SPacketServerData()).targetMonitor);
        s.targetMonitor = true;
        assertTrue(copy(s, new SPacketServerData()).targetMonitor);
    }
    @Test void requestPreservesDimensionAndInstance() {
        CPacketTarget c = new CPacketTarget();
        c.request = 72; c.seconds = 25; c.dimension = -1; c.pos = new BlockPos(-87, 74, 289); c.blockId = 1234;
        CPacketTarget block = copy(c, new CPacketTarget());
        assertEquals(c.pos, block.pos); assertEquals(1234, block.blockId); assertEquals(-1, block.dimension);
        c.entity = UUID.randomUUID();
        CPacketTarget entity = copy(c, new CPacketTarget());
        assertEquals(c.entity, entity.entity); assertNull(entity.pos); assertEquals(72, entity.request);
    }
    @Test void resultAndRejectionAreCorrelated() {
        TargetReport r = new TargetReport(); r.reason = "unloaded"; r.elapsed = 50;
        r.tick.periods = 4; r.tick.calls = 3; r.tick.total = 30; r.tick.peak = 12; r.tick.samples = 2;
        r.tick.stacks.put("Machine.tick\nWorld.update", 2L);
        SPacketTarget result = copy(new SPacketTarget(9, null, r), new SPacketTarget());
        assertEquals(9, result.request); assertEquals("unloaded", result.report.reason);
        assertEquals(r.tick.stacks, result.report.tick.stacks); assertEquals(3, result.report.tick.calls);
        assertEquals(30, result.report.tick.total); assertEquals(12, result.report.tick.peak);
        SPacketTarget rejection = copy(new SPacketTarget(10, "No permission", null), new SPacketTarget());
        assertNull(rejection.report); assertEquals("No permission", rejection.error); assertEquals(10, rejection.request);
    }
}
