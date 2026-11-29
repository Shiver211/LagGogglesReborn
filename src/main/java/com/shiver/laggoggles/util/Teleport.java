package com.shiver.laggoggles.util;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.DimensionManager;

public final class Teleport {
    private Teleport() {
    }

    /** 已校验权限；只在服务端主线程调用。 */
    public static void teleportPlayer(EntityPlayerMP player, int dim, double x, double y, double z) {
        if (player.dimension != dim) {
            WorldServer target = DimensionManager.isDimensionRegistered(dim) ? player.server.getWorld(dim) : null;
            if (target == null || target.provider.getDimension() != dim) {
                player.sendMessage(new TextComponentString(TextFormatting.RED + "That dimension is unavailable."));
                return;
            }
            player.dismountRidingEntity();
            player.changeDimension(dim, (world, entity, yaw) ->
                    entity.setLocationAndAngles(x, y, z, yaw, entity.rotationPitch));
            if (player.dimension != dim) {
                player.sendMessage(new TextComponentString(TextFormatting.RED + "Teleport cancelled."));
                return;
            }
        } else {
            player.dismountRidingEntity();
            player.setPositionAndUpdate(x, y, z);
        }
        player.sendMessage(new TextComponentString(
                TextFormatting.GREEN + "Teleported to: " + TextFormatting.GRAY
                        + " Dim: " + dim + TextFormatting.WHITE
                        + ", " + (int) x + ", " + (int) y + ", " + (int) z));
    }
}
