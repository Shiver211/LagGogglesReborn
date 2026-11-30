package com.shiver.laggoggles.packet;

import com.shiver.laggoggles.target.TargetBinding;
import io.netty.buffer.ByteBuf;
import net.minecraft.block.Block;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import java.util.UUID;

public final class CPacketTarget implements IMessage {
    public int request, seconds, dimension, blockId;
    public UUID entity;
    public BlockPos pos;

    public CPacketTarget() {}
    public CPacketTarget(int id, int seconds, TargetBinding target) {
        request = id;
        this.seconds = seconds;
        dimension = target.world.provider.getDimension();
        if (target.entity != null) entity = target.entity.getUniqueID();
        else {
            pos = target.pos;
            blockId = Block.getIdFromBlock(target.block);
        }
    }
    public void fromBytes(ByteBuf b) {
        request = b.readInt(); seconds = b.readInt(); dimension = b.readInt();
        if (b.readBoolean()) entity = new UUID(b.readLong(), b.readLong());
        else { pos = BlockPos.fromLong(b.readLong()); blockId = b.readInt(); }
    }
    public void toBytes(ByteBuf b) {
        b.writeInt(request).writeInt(seconds).writeInt(dimension).writeBoolean(entity != null);
        if (entity != null) b.writeLong(entity.getMostSignificantBits()).writeLong(entity.getLeastSignificantBits());
        else b.writeLong(pos.toLong()).writeInt(blockId);
    }
}
