package com.shiver.laggoggles.packet;

import com.shiver.laggoggles.target.TargetReport;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.PacketBuffer;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import java.util.Map;

/** Only server tick data crosses the network. */
public final class SPacketTarget implements IMessage {
    public int request;
    public String error;
    public TargetReport report;

    public SPacketTarget() {}
    public SPacketTarget(int id, String error, TargetReport report) {
        request = id; this.error = error; this.report = report;
    }
    public void toBytes(ByteBuf buf) {
        PacketBuffer b = new PacketBuffer(buf);
        b.writeInt(request).writeBoolean(report != null);
        if (report == null) { b.writeString(error); return; }
        b.writeString(report.reason).writeLong(report.elapsed);
        TargetReport.Stats s = report.tick;
        b.writeLong(s.periods).writeLong(s.calls).writeLong(s.total).writeLong(s.peak).writeLong(s.samples);
        b.writeByte(s.stacks.size());
        for (Map.Entry<String, Long> e : s.stacks.entrySet()) b.writeString(e.getKey()).writeLong(e.getValue());
    }
    public void fromBytes(ByteBuf buf) {
        PacketBuffer b = new PacketBuffer(buf);
        request = b.readInt();
        if (!b.readBoolean()) { error = b.readString(256); return; }
        report = new TargetReport();
        report.reason = b.readString(32); report.elapsed = b.readLong();
        TargetReport.Stats s = report.tick;
        s.periods = b.readLong(); s.calls = b.readLong(); s.total = b.readLong();
        s.peak = b.readLong(); s.samples = b.readLong();
        int count = b.readUnsignedByte();
        if (count > TargetReport.TOP) throw new IllegalArgumentException("Too many target stacks");
        for (int i = 0; i < count; i++) s.stacks.put(b.readString(3000), b.readLong());
    }
}
