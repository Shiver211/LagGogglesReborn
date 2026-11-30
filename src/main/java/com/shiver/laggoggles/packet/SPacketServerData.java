package com.shiver.laggoggles.packet;

import com.shiver.laggoggles.profiler.ProfileManager;
import com.shiver.laggoggles.server.ServerConfig;
import com.shiver.laggoggles.util.Perms;

import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;

public class SPacketServerData implements IMessage {

    public boolean hasResult;
    public boolean targetMonitor;
    public Perms.Permission permission;
    public int maxProfileTime;
    public boolean canSeeEventSubScribers;

    public SPacketServerData() {
    }

    /** 只在服务端主线程生成快照。 */
    public SPacketServerData(EntityPlayerMP player) {
        targetMonitor = true;
        permission = Perms.getPermission(player);
        hasResult = permission.allows(Perms.Permission.GET) && ProfileManager.latestWorld() != null;
        maxProfileTime = ServerConfig.NON_OPS_MAX_PROFILE_TIME;
        canSeeEventSubScribers = ServerConfig.ALLOW_NON_OPS_TO_SEE_EVENT_SUBSCRIBERS;
    }

    @Override
    public void fromBytes(ByteBuf byteBuf) {
        hasResult = byteBuf.readBoolean();
        permission = Perms.Permission.values()[byteBuf.readInt()];
        maxProfileTime = byteBuf.readInt();
        canSeeEventSubScribers = byteBuf.readBoolean();
        targetMonitor = byteBuf.isReadable() && byteBuf.readBoolean();
    }

    @Override
    public void toBytes(ByteBuf byteBuf) {
        byteBuf.writeBoolean(hasResult);
        byteBuf.writeInt(permission.ordinal());
        byteBuf.writeInt(maxProfileTime);
        byteBuf.writeBoolean(canSeeEventSubScribers);
        if (targetMonitor) byteBuf.writeBoolean(true); // Optional suffix; legacy clients read only the prefix.
    }
}
