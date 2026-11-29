package com.shiver.laggoggles.profiler;

import com.shiver.laggoggles.mixin.EventOwner;
import com.shiver.laggoggles.util.ThreadChecker;

import net.minecraft.entity.Entity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.ModContainer;
import net.minecraftforge.fml.common.eventhandler.ASMEventHandler;
import net.minecraftforge.fml.common.eventhandler.Event;

import java.io.File;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Hot-path bridge. Idle hooks do not consult Minecraft, read a clock, or allocate a sample. */
public final class Samples {

    static volatile Recording world;
    static volatile Recording frames;

    private static final Map<ModContainer, String> OWNERS = new ConcurrentHashMap<>();

    private Samples() {
    }

    public static long beginWorld() {
        Recording r = world;
        if (r == null) {
            return 0;
        }
        long now = System.nanoTime();
        return r == world ? now : 0;
    }

    public static long beginFrame() {
        Recording r = frames;
        if (r == null) {
            return 0;
        }
        long now = System.nanoTime();
        return r == frames ? now : 0;
    }

    public static long beginEvent() {
        Recording w = world;
        Recording f = frames;
        if (w == null && f == null) {
            return 0;
        }
        long now = System.nanoTime();
        return w == world && f == frames ? now : 0;
    }

    public static void entity(long start, Entity entity) {
        Recording r = world;
        if (start == 0 || r == null) {
            return;
        }
        long end = System.nanoTime();
        if (entity.world != null && !entity.world.isRemote) {
            r.entity(entity.world.provider.getDimension(), entity.getUniqueID(), start, end);
        }
    }

    public static void block(long start, World w, BlockPos pos) {
        Recording r = world;
        if (start == 0 || r == null) {
            return;
        }
        long end = System.nanoTime();
        if (!w.isRemote) {
            r.block(w.provider.getDimension(), pos.toLong(), start, end);
        }
    }

    public static void tile(long start, TileEntity tile) {
        Recording r = world;
        if (start == 0 || r == null) {
            return;
        }
        long end = System.nanoTime();
        World w = tile.getWorld();
        if (w != null && !w.isRemote) {
            r.block(w.provider.getDimension(), tile.getPos().toLong(), start, end);
        }
    }

    public static void renderedEntity(long start, Entity entity) {
        Recording r = frames;
        if (start == 0 || r == null) {
            return;
        }
        long end = System.nanoTime();
        if (entity.world != null) {
            r.entity(entity.world.provider.getDimension(), entity.getUniqueID(), start, end);
        }
    }

    public static void renderedTile(long start, TileEntity tile) {
        Recording r = frames;
        if (start == 0 || r == null) {
            return;
        }
        long end = System.nanoTime();
        if (tile.hasWorld()) {
            r.block(tile.getWorld().provider.getDimension(), tile.getPos().toLong(), start, end);
        }
    }

    public static void event(long start, ASMEventHandler handler, Event event) {
        if (start == 0) {
            return;
        }
        long end = System.nanoTime();
        TimingManager.EventTimings.ThreadType type = ThreadChecker.getThreadType();
        Recording r = type == TimingManager.EventTimings.ThreadType.CLIENT ? frames : world;
        if (r == null) {
            return;
        }
        ModContainer owner = ((EventOwner) handler).laggoggles$owner();
        String label = owner == null ? "Forge" : OWNERS.computeIfAbsent(owner, Samples::label);
        r.event(new TimingManager.EventTimings(label, event.getClass(), type), start, end);
    }

    private static String label(ModContainer mod) {
        File file = mod.getSource();
        return file == null ? mod.getName() : mod.getName() + " (" + file.getName() + ")";
    }

    public static void serverTick() {
        Recording r = world;
        if (r != null) {
            r.count(System.nanoTime());
        }
    }

    public static void frame() {
        Recording r = frames;
        if (r != null) {
            r.count(System.nanoTime());
        }
    }
}
