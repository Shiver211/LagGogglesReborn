package com.shiver.laggoggles.profiler;

import com.shiver.laggoggles.packet.ObjectData;
import com.shiver.laggoggles.util.Side;

import it.unimi.dsi.fastutil.longs.Long2LongMap;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.util.Map;
import java.util.UUID;

/** Only called on the logical owner thread, after all writers have been sealed. No chunk is force-loaded. */
final class SnapshotBuilder {

    private SnapshotBuilder() {
    }

    static ProfileResult build(Recording r, ScanType type) {
        boolean fps = type == ScanType.FPS;
        ProfileResult out = new ProfileResult(r.start, r.start + r.duration, fps ? 0 : r.count, Side.getSide(), type);
        if (fps) {
            out.setFrames(r.count);
            addClient(out, r);
        } else {
            for (Map.Entry<Integer, Recording.Dimension> entry : r.dimensions.entrySet()) {
                WorldServer world = DimensionManager.getWorld(entry.getKey());
                if (world == null) {
                    continue;
                }
                Recording.Dimension dim = entry.getValue();
                for (Object2LongMap.Entry<UUID> row : dim.entities.object2LongEntrySet()) {
                    Entity entity = world.getEntityFromUuid(row.getKey());
                    if (entity != null) {
                        addEntity(out, entity, row.getLongValue(), false);
                    }
                }
                addBlocks(out, world, dim, false);
            }
        }
        for (Object2LongMap.Entry<TimingManager.EventTimings> e : r.events.object2LongEntrySet()) {
            out.addData(new ObjectData(e.getKey(), e.getLongValue()));
        }
        out.lock();
        return out;
    }

    @SideOnly(net.minecraftforge.fml.relauncher.Side.CLIENT)
    private static void addClient(ProfileResult out, Recording r) {
        World world = Minecraft.getMinecraft().world;
        if (world == null) {
            return;
        }
        Recording.Dimension dim = r.dimensions.get(world.provider.getDimension());
        if (dim == null) {
            return;
        }
        // WorldClient has no UUID index. Traverse once, not once per sample.
        for (Entity entity : world.loadedEntityList) {
            long time = dim.entities.getLong(entity.getUniqueID());
            if (time > 0) {
                addEntity(out, entity, time, true);
            }
        }
        addBlocks(out, world, dim, true);
    }

    private static void addEntity(ProfileResult out, Entity e, long n, boolean fps) {
        String name;
        try {
            name = e.getName();
        } catch (RuntimeException badModLabel) {
            name = e.getClass().getSimpleName();
        }
        out.addData(new ObjectData(
                e.world.provider.getDimension(),
                name,
                e.getClass().getName(),
                e.getUniqueID(),
                n,
                fps ? ObjectData.Type.GUI_ENTITY : ObjectData.Type.ENTITY));
    }

    private static void addBlocks(ProfileResult out, World w, Recording.Dimension dim, boolean fps) {
        for (Long2LongMap.Entry row : dim.blocks.long2LongEntrySet()) {
            BlockPos pos = BlockPos.fromLong(row.getLongKey());
            if (!w.isBlockLoaded(pos)) {
                continue;
            }
            TileEntity tile = w.getChunk(pos).getTileEntity(pos, Chunk.EnumCreateEntityType.CHECK);
            Block block = w.getBlockState(pos).getBlock();
            if (fps && tile == null) {
                continue;
            }
            Class<?> cls = tile == null ? block.getClass() : tile.getClass();
            String label;
            try {
                ITextComponent text = tile == null ? null : tile.getDisplayName();
                label = text != null
                        ? text.getFormattedText()
                        : tile == null ? block.getLocalizedName() : cls.getSimpleName();
            } catch (RuntimeException badModLabel) {
                label = cls.getSimpleName();
            }
            ObjectData.Type kind = fps
                    ? ObjectData.Type.GUI_BLOCK
                    : (tile == null ? ObjectData.Type.BLOCK : ObjectData.Type.TILE_ENTITY);
            out.addData(new ObjectData(w.provider.getDimension(), label, cls.getName(), pos, row.getLongValue(), kind));
        }
    }
}
