package com.shiver.laggoggles.profiler;

import com.shiver.laggoggles.client.gui.GuiScanResultsWorld.LagSource;
import com.shiver.laggoggles.packet.ObjectData;
import com.shiver.laggoggles.packet.SPacketScanResult;
import com.shiver.laggoggles.util.Side;

import net.minecraft.entity.player.EntityPlayerMP;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/** A completed profile can be shared. copy()/copyStatsOnly() produce editable views for permissions and filters. */
public class ProfileResult {

    public static final ProfileResult EMPTY_RESULT = new ProfileResult(0, 0, 0, Side.UNKNOWN, ScanType.EMPTY);

    static {
        EMPTY_RESULT.lock();
    }

    private final long startTime;
    private final long endTime;
    private final long tickCount;
    private final Side side;
    private final ScanType type;

    private long frames;
    private boolean locked;

    private final List<ObjectData> rows = new ArrayList<>();
    private final List<ObjectData> view = Collections.unmodifiableList(rows);
    private volatile List<LagSource> ranked;

    public ProfileResult(long start, long end, long ticks, Side side, ScanType type) {
        this.startTime = start;
        this.endTime = end;
        this.tickCount = ticks;
        this.side = side;
        this.type = type;
    }

    public long getStartTime() {
        return startTime;
    }

    public long getEndTime() {
        return endTime;
    }

    public long getTotalTime() {
        return endTime - startTime;
    }

    public long getTickCount() {
        return tickCount;
    }

    public long getTotalFrames() {
        return frames;
    }

    public Side getSide() {
        return side;
    }

    public ScanType getType() {
        return type;
    }

    public double getTPS() {
        return rate(tickCount);
    }

    public double getFPS() {
        return rate(frames);
    }

    private double rate(long count) {
        return getTotalTime() > 0 ? count * 1e9 / getTotalTime() : 0;
    }

    public double getNanoPerFrame() {
        return frames > 0 ? (double) getTotalTime() / frames : 0;
    }

    public void lock() {
        locked = true;
    }

    private void editable() {
        if (locked) {
            throw new IllegalStateException("Use copy() to edit a completed profile");
        }
    }

    public void setFrames(long frames) {
        editable();
        this.frames = frames;
    }

    public void addData(ObjectData data) {
        editable();
        rows.add(data);
    }

    public boolean removeData(ObjectData data) {
        editable();
        return rows.remove(data);
    }

    public boolean addAll(Collection<? extends ObjectData> data) {
        editable();
        return rows.addAll(data);
    }

    public List<ObjectData> getData() {
        return view;
    }

    public ProfileResult copyStatsOnly() {
        ProfileResult result = new ProfileResult(startTime, endTime, tickCount, side, type);
        result.frames = frames;
        return result;
    }

    public ProfileResult copy() {
        ProfileResult result = copyStatsOnly();
        result.addAll(rows);
        return result;
    }

    /** The 5.9 binary name is a static nested data class; sorting does not load its enclosing screen. */
    public List<LagSource> getLagSources() {
        if (ranked != null) {
            return ranked;
        }
        List<LagSource> sorted = new ArrayList<>(rows.size());
        for (ObjectData row : rows) {
            sorted.add(new LagSource(row.<Long>getValue(ObjectData.Entry.NANOS), row));
        }
        Collections.sort(sorted);
        List<LagSource> result = Collections.unmodifiableList(sorted);
        if (locked) {
            ranked = result;
        }
        return result;
    }

    /** One terminal packet even when permissions filter out every object. Same 5.9 network layout. */
    public List<SPacketScanResult> createPackets(EntityPlayerMP player) {
        List<SPacketScanResult> packets = new ArrayList<>();
        for (int from = 0; ; from += 50) {
            int to = Math.min(from + 50, rows.size());
            SPacketScanResult packet = new SPacketScanResult();
            packet.startTime = startTime;
            packet.endTime = endTime;
            packet.totalTime = getTotalTime();
            packet.tickCount = tickCount;
            packet.side = side;
            packet.type = type;
            packet.totalFrames = frames;
            packet.DATA.addAll(rows.subList(from, to));
            packet.hasMore = to < rows.size();
            packets.add(packet);
            if (!packet.hasMore) {
                return packets;
            }
        }
    }
}
