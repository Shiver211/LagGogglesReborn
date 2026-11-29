package com.shiver.laggoggles.extra;

import com.shiver.laggoggles.profiler.Samples;

import net.minecraft.entity.Entity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Runtime only. Generated bridges do not need to resolve any additional game types. */
public final class DirectTickHooks {
    private DirectTickHooks() {}

    public static long beginNested(Object target, Object enclosingTick) {
        return target == enclosingTick ? 0L : Samples.beginWorld();
    }

    public static void endObject(long start, Object target, boolean tile, boolean throwing) {
        if (start == 0 || target == null) {
            return;
        }
        try {
            if (!tile) {
                Samples.entity(start, (Entity) target);
            } else if (target instanceof TileEntity) {
                Samples.tile(start, (TileEntity) target);
            }
        } catch (Throwable failure) {
            if (!throwing) {
                // Keep the original tick exception, even if metadata is unavailable.
                throw failure;
            }
        }
    }

    // Blocks are singletons. Share the actual dispatch scope with the vanilla world mixins;
    // inferring the enclosing position from a mod's locals would break on reassignment/mutation.
    private static final class BlockScope {
        static final ThreadLocal<BlockScope> TOP = ThreadLocal.withInitial(() -> new BlockScope(null));

        final BlockScope parent;
        BlockScope child;
        Object block;
        World world;
        BlockPos pos;

        BlockScope(BlockScope parent) {
            this.parent = parent;
        }
    }

    public static long beginBlock(Object block, Object world, Object position) {
        long start = Samples.beginWorld();
        if (start == 0 || block == null || world == null || position == null) {
            return 0;
        }
        BlockScope outer = BlockScope.TOP.get();
        BlockPos snapshot;
        try {
            if (outer.block == block && outer.world == world && outer.pos.equals(position)) {
                return 0;
            }
            snapshot = ((BlockPos) position).toImmutable(); // Ordinary BlockPos returns itself.
        } catch (Throwable badPosition) {
            return 0; // An optional mod's position metadata must not prevent the real tick.
        }
        BlockScope next = outer.child;
        if (next == null) {
            next = new BlockScope(outer);
            outer.child = next;
        }
        next.pos = snapshot;
        next.block = block;
        next.world = (World) world;
        BlockScope.TOP.set(next);
        return start;
    }

    public static void endBlock(long start, boolean throwing) {
        if (start == 0) {
            return;
        }
        BlockScope scope = BlockScope.TOP.get();
        try {
            Samples.block(start, scope.world, scope.pos);
        } catch (Throwable failure) {
            if (!throwing) {
                throw failure;
            }
        } finally {
            BlockScope.TOP.set(scope.parent);
            scope.block = null;
            scope.world = null;
            scope.pos = null; // Reuse the depth slot, never retain game objects between calls.
        }
    }
}
