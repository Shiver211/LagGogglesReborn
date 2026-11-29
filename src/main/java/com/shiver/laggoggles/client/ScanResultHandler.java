package com.shiver.laggoggles.client;

import com.shiver.laggoggles.client.gui.GuiProfile;
import com.shiver.laggoggles.client.gui.LagOverlayGui;
import com.shiver.laggoggles.packet.ObjectData;
import com.shiver.laggoggles.packet.SPacketScanResult;
import com.shiver.laggoggles.profiler.ProfileManager;
import com.shiver.laggoggles.profiler.ProfileResult;
import com.shiver.laggoggles.profiler.ScanType;
import com.shiver.laggoggles.util.Calculations;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

public class ScanResultHandler implements IMessageHandler<SPacketScanResult, IMessage> {
    private static ProfileResult pending;

    static void reset() {
        pending = null;
    }

    @Override
    public IMessage onMessage(SPacketScanResult message, MessageContext context) {
        ClientProxy.receive(context, () -> accept(message));
        return null;
    }

    private static void accept(SPacketScanResult message) {
        // The old protocol has no transfer ID; consecutive fragments share their scan metadata.
        if (pending == null
                || pending.getStartTime() != message.startTime
                || pending.getEndTime() != message.endTime
                || pending.getType() != message.type
                || pending.getSide() != message.side
                || pending.getTickCount() != message.tickCount
                || pending.getTotalFrames() != message.totalFrames) {
            pending = new ProfileResult(
                    message.startTime,
                    message.endTime,
                    message.tickCount,
                    message.side,
                    message.type);
            pending.setFrames(message.totalFrames);
        }

        for (ObjectData row : message.DATA) {
            if (message.type != ScanType.WORLD
                    || Calculations.muPerTickCustomTotals(row.getValue(ObjectData.Entry.NANOS), message.tickCount)
                            >= ClientConfig.MINIMUM_AMOUNT_OF_MICROSECONDS_THRESHOLD) {
                pending.addData(row);
            }
        }

        if (!message.hasMore) {
            ProfileResult result = pending;
            pending = null;
            result.lock();
            ProfileManager.LAST_PROFILE_RESULT.set(result);
            if (result.getType() == ScanType.WORLD) {
                ServerDataPacketHandler.SERVER_HAS_RESULT = true;
            }
            LagOverlayGui.show(result);
            GuiProfile.onServerReply();
            ProfileManager.postReceived(result);
        }
    }
}
