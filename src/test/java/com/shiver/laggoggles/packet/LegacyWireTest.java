package com.shiver.laggoggles.packet;

import com.shiver.laggoggles.profiler.ProfileResult;
import com.shiver.laggoggles.profiler.ScanType;
import com.shiver.laggoggles.util.Perms;
import com.shiver.laggoggles.util.Side;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class LegacyWireTest {
    private static final UUID ENTITY_ID = new UUID(0x0123456789ABCDEFL, 0xFEDCBA9876543210L);

    @Test
    void clientRequestsUseLegacyPayloads() {
        assertWire(new CPacketRequestServerData(), new CPacketRequestServerData(), Unpooled.buffer());
        assertWire(new CPacketRequestResult(), new CPacketRequestResult(), Unpooled.buffer());
        CPacketRequestScan scan = new CPacketRequestScan();
        scan.length = 25;
        assertWire(scan, new CPacketRequestScan(), Unpooled.buffer().writeInt(25));
        assertWire(new CPacketRequestEntityTeleport(ENTITY_ID), new CPacketRequestEntityTeleport(),
                Unpooled.buffer().writeLong(0x0123456789ABCDEFL).writeLong(0xFEDCBA9876543210L));
        ObjectData block = new ObjectData(-1, "block", "Block", new BlockPos(-50, 65, 70), 20L, ObjectData.Type.BLOCK);
        assertWire(new CPacketRequestTileEntityTeleport(block), new CPacketRequestTileEntityTeleport(),
                Unpooled.buffer().writeInt(-1).writeInt(-50).writeInt(65).writeInt(70));
    }

    @Test
    void statusMessageAndServerDataUseLegacyPayloads() {
        ByteBuf status = Unpooled.buffer().writeBoolean(true).writeInt(18);
        legacyString(status, "甲");
        assertWire(new SPacketProfileStatus(true, 18, "甲"), new SPacketProfileStatus(), status);

        ByteBuf message = Unpooled.buffer();
        legacyString(message, "No permission");
        message.writeInt(3);
        assertWire(new SPacketMessage("No permission"), new SPacketMessage(), message);

        SPacketServerData data = new SPacketServerData();
        data.hasResult = true;
        data.permission = Perms.Permission.START;
        data.maxProfileTime = 20;
        data.canSeeEventSubScribers = false;
        assertWire(data, new SPacketServerData(),
                Unpooled.buffer().writeBoolean(true).writeInt(2).writeInt(20).writeBoolean(false));
    }

    @Test
    void scanResultUsesLegacyHeaderAndObjectOrdinals() {
        ProfileResult scan = new ProfileResult(100, 1100, 22, Side.DEDICATED_SERVER, ScanType.WORLD);
        scan.addData(new ObjectData(-1, "Cow", "ExampleCow", ENTITY_ID, 6L, ObjectData.Type.ENTITY));
        scan.addData(new ObjectData(
                3, "Tile", "ExampleTile", new BlockPos(8, 64, -7), 7L, ObjectData.Type.TILE_ENTITY));
        scan.addData(new ObjectData("class Listener", "class ExampleEvent", 2, 15L));
        ByteBuf legacy = Unpooled.buffer().writeLong(22).writeBoolean(false).writeLong(1100).writeLong(100)
                .writeLong(1000).writeLong(0).writeInt(0).writeInt(0).writeInt(3);
        // 实体：type、entry 数量、按编号排序的 entry。
        legacy.writeInt(0).writeInt(5).writeInt(0).writeInt(-1).writeInt(1);
        legacyString(legacy, "Cow");
        legacy.writeInt(2).writeLong(0x0123456789ABCDEFL).writeLong(0xFEDCBA9876543210L).writeInt(3);
        legacyString(legacy, "ExampleCow");
        legacy.writeInt(12).writeLong(6);
        // 方块实体。
        legacy.writeInt(1).writeInt(7).writeInt(0).writeInt(3).writeInt(4);
        legacyString(legacy, "Tile");
        legacy.writeInt(5).writeInt(8).writeInt(6).writeInt(64).writeInt(7).writeInt(-7).writeInt(8);
        legacyString(legacy, "ExampleTile");
        legacy.writeInt(12).writeLong(7);
        // 事件：不带 WORLD_ID。
        legacy.writeInt(3).writeInt(4).writeInt(9);
        legacyString(legacy, "Listener");
        legacy.writeInt(10);
        legacyString(legacy, "ExampleEvent");
        legacy.writeInt(11).writeInt(2).writeInt(12).writeLong(15);
        assertWire(scan.createPackets(null).get(0), new SPacketScanResult(), legacy);
    }

    @Test
    void statsOnlyAndMultipartResultsAlwaysHaveATerminalPacket() {
        ProfileResult scan = new ProfileResult(100, 1000, 20, Side.CLIENT_WITH_SERVER, ScanType.WORLD);
        for (int i = 0; i < 101; i++) {
            scan.addData(new ObjectData("Listener", "Event", 0, i));
        }
        List<SPacketScanResult> packets = scan.createPackets(null);
        assertEquals(3, packets.size());
        assertEquals(50, packets.get(0).DATA.size());
        assertEquals(50, packets.get(1).DATA.size());
        assertEquals(1, packets.get(2).DATA.size());
        assertTrue(packets.get(0).hasMore);
        assertTrue(packets.get(1).hasMore);
        assertFalse(packets.get(2).hasMore);

        List<SPacketScanResult> empty = scan.copyStatsOnly().createPackets(null);
        assertEquals(1, empty.size());
        assertWire(empty.get(0), new SPacketScanResult(), Unpooled.buffer().writeLong(20).writeBoolean(false)
                .writeLong(1000).writeLong(100).writeLong(900).writeLong(0).writeInt(2).writeInt(0).writeInt(0));
    }

    private static void legacyString(ByteBuf bytes, String text) {
        byte[] utf8 = text.getBytes(StandardCharsets.UTF_8);
        assertTrue(utf8.length < 128);
        bytes.writeByte(utf8.length).writeBytes(utf8);
    }

    private static void assertWire(IMessage message, IMessage decoded, ByteBuf legacy) {
        ByteBuf actual = Unpooled.buffer();
        try {
            byte[] expected = ByteBufUtil.getBytes(legacy);
            message.toBytes(actual);
            assertArrayEquals(expected, ByteBufUtil.getBytes(actual));
            decoded.fromBytes(legacy);
            assertFalse(legacy.isReadable());
            decoded.toBytes(actual.clear());
            assertArrayEquals(expected, ByteBufUtil.getBytes(actual));
        } finally {
            actual.release();
            legacy.release();
        }
    }
}
