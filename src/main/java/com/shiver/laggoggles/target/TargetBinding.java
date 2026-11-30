package com.shiver.laggoggles.target;

import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;

/** Resolved on each side separately. Never resolve a replacement object during a session. */
public final class TargetBinding {
    public final World world;
    public final Entity entity;
    public final BlockPos pos;
    public final Block block;
    public final TileEntity tile;

    private TargetBinding(World world, Entity entity, BlockPos pos, Block block, TileEntity tile) {
        this.world = world;
        this.entity = entity;
        this.pos = pos;
        this.block = block;
        this.tile = tile;
    }

    public static TargetBinding entity(Entity e) {
        return new TargetBinding(e.world, e, null, null, null);
    }

    public static TargetBinding block(World w, BlockPos p) {
        if (!w.isBlockLoaded(p) || w.isAirBlock(p)) return null;
        return new TargetBinding(w, null, p.toImmutable(), w.getBlockState(p).getBlock(), tileAt(w, p));
    }

    private static TileEntity tileAt(World world, BlockPos pos) {
        return world.getChunk(pos).getTileEntity(pos, Chunk.EnumCreateEntityType.CHECK);
    }

    public String lost(World current) {
        if (current != world) return "world";
        if (entity != null) {
            if (entity.isDead) return "gone";
            return world.getEntityByID(entity.getEntityId()) == entity ? null : "unloaded";
        }
        if (!world.isBlockLoaded(pos)) return "unloaded";
        return world.getBlockState(pos).getBlock() == block && tileAt(world, pos) == tile ? null : "replaced";
    }
}
