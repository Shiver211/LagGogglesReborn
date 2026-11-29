package com.shiver.laggoggles.util;

import com.shiver.laggoggles.packet.ObjectData;
import com.shiver.laggoggles.profiler.ProfileResult;
import com.shiver.laggoggles.server.ServerConfig;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;

import javax.annotation.Nullable;

public final class Perms {
    private Perms() {
    }

    public enum Permission {
        NONE,
        GET,
        START,
        FULL;

        public boolean allows(Permission required) {
            return ordinal() >= required.ordinal();
        }
    }

    @Nullable
    public static EntityPlayerMP getPlayer(ICommandSender sender) {
        if (sender instanceof EntityPlayerMP) {
            return (EntityPlayerMP) sender;
        }
        Entity entity = sender.getCommandSenderEntity();
        return entity instanceof EntityPlayerMP ? (EntityPlayerMP) entity : null;
    }

    public static Permission getPermission(ICommandSender sender) {
        if (sender instanceof EntityPlayer) {
            return getPermission((EntityPlayer) sender);
        }
        EntityPlayerMP player = getPlayer(sender);
        if (player != null) {
            return getPermission(player);
        }
        return sender.canUseCommand(2, "laggoggles") ? Permission.FULL : Permission.NONE;
    }

    public static Permission getPermission(EntityPlayer player) {
        MinecraftServer server = player.getServer();
        if (server == null) {
            return Permission.NONE;
        }
        if (!server.isDedicatedServer()
                || server.getPlayerList().getOppedPlayers().getPermissionLevel(player.getGameProfile()) > 0) {
            return Permission.FULL;
        }
        return ServerConfig.NON_OP_PERMISSION_LEVEL;
    }

    public static boolean hasPermission(EntityPlayer player, Permission required) {
        return getPermission(player).allows(required);
    }

    public static ProfileResult getResultFor(EntityPlayerMP player, ProfileResult result) {
        Permission permission = getPermission(player);
        if (permission == Permission.NONE) {
            return ProfileResult.EMPTY_RESULT;
        }
        if (permission == Permission.FULL) {
            return result;
        }
        ProfileResult filtered = result.copyStatsOnly();
        for (ObjectData data : result.getData()) {
            if (isInRange(data, player)) {
                filtered.addData(data);
            }
        }
        return filtered;
    }

    public static boolean isInRange(ObjectData data, EntityPlayerMP player) {
        if (data.type == ObjectData.Type.EVENT_BUS_LISTENER) {
            return ServerConfig.ALLOW_NON_OPS_TO_SEE_EVENT_SUBSCRIBERS;
        }
        if (data.<Integer>getValue(ObjectData.Entry.WORLD_ID) != player.dimension) {
            return false;
        }
        switch (data.type) {
            case ENTITY:
                Entity entity = player.getServerWorld().getEntityFromUuid(data.getValue(ObjectData.Entry.ENTITY_UUID));
                return entity != null && checkRange(player, entity.posX, entity.posY, entity.posZ);
            case BLOCK:
            case TILE_ENTITY:
                return checkRange(
                        player,
                        data.<Integer>getValue(ObjectData.Entry.BLOCK_POS_X).doubleValue(),
                        data.<Integer>getValue(ObjectData.Entry.BLOCK_POS_Y).doubleValue(),
                        data.<Integer>getValue(ObjectData.Entry.BLOCK_POS_Z).doubleValue());
            default:
                return false;
        }
    }

    public static boolean checkRange(EntityPlayerMP player, double x, double y, double z) {
        return checkRange(
                x - player.posX,
                z - player.posZ,
                player.posY,
                y,
                ServerConfig.NON_OPS_MAX_HORIZONTAL_RANGE,
                ServerConfig.NON_OPS_MAX_VERTICAL_RANGE,
                ServerConfig.NON_OPS_WHITELIST_HEIGHT_ABOVE);
    }

    static boolean checkRange(double dx, double dz, double playerY, double y,
                              double horizontal, double vertical, int whitelistHeight) {
        double dy = y - playerY;
        return dx * dx + dz * dz <= horizontal * horizontal
                && (y > whitelistHeight || dy * dy <= vertical * vertical);
    }
}
