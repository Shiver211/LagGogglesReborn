package com.shiver.laggoggles.mixin;

import com.shiver.laggoggles.target.TargetMonitor;
import com.shiver.laggoggles.target.TargetRecording;

import com.shiver.laggoggles.extra.DirectTickHooks;
import com.shiver.laggoggles.profiler.Samples;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ITickable;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Random;

@Mixin(World.class)
abstract class MixinWorld {
    @Shadow
    @Final
    public boolean isRemote;

    // updateEntities has a separate weather-effect loop. The normal entity and player loops
    // enter updateEntityWithOptionalForce, which also dispatches passengers recursively.
    @WrapOperation(
            method = {
                    "updateEntities()V",
                    "updateEntityWithOptionalForce(Lnet/minecraft/entity/Entity;Z)V"
            },
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/entity/Entity;onUpdate()V"
            ),
            require = 2
    )
    private void laggoggles$tickEntity(Entity entity, Operation<Void> original) {
        long start = isRemote ? 0 : Samples.beginWorld();
        TargetRecording target = TargetMonitor.object(entity, false);
        try {
            original.call(entity);
        } finally {
            TargetRecording.end(target);
            if (start != 0) {
                Samples.entity(start, entity);
            }
        }
    }

    @WrapOperation(
            method = "updateEntityWithOptionalForce(Lnet/minecraft/entity/Entity;Z)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/entity/Entity;updateRidden()V"
            )
    )
    private void laggoggles$tickPassenger(Entity entity, Operation<Void> original) {
        long start = isRemote ? 0 : Samples.beginWorld();
        TargetRecording target = TargetMonitor.object(entity, false);
        try {
            original.call(entity);
        } finally {
            TargetRecording.end(target);
            if (start != 0) {
                Samples.entity(start, entity);
            }
        }
    }

    @WrapOperation(
            method = "updateEntities()V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/util/ITickable;update()V"
            )
    )
    private void laggoggles$tickTile(ITickable tickable, Operation<Void> original) {
        long start = isRemote ? 0 : Samples.beginWorld();
        TargetRecording target = TargetMonitor.object(tickable, false);
        try {
            original.call(tickable);
        } finally {
            TargetRecording.end(target);
            if (start != 0) {
                Samples.tile(start, (TileEntity) tickable);
            }
        }
    }

    @WrapOperation(
            method = "immediateBlockTick(Lnet/minecraft/util/math/BlockPos;"
                    + "Lnet/minecraft/block/state/IBlockState;Ljava/util/Random;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/block/Block;updateTick(Lnet/minecraft/world/World;"
                            + "Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;"
                            + "Ljava/util/Random;)V"
            )
    )
    private void laggoggles$tickBlockImmediately(Block block, World world, BlockPos pos, IBlockState state, Random rand,
                                                 Operation<Void> original) {
        long start = world.isRemote ? 0 : DirectTickHooks.beginBlock(block, world, pos);
        TargetRecording target = TargetMonitor.block(block, world, pos);
        boolean throwing = true;
        try {
            original.call(block, world, pos, state, rand);
            throwing = false;
        } finally {
            TargetRecording.end(target);
            if (start != 0) {
                DirectTickHooks.endBlock(start, throwing);
            }
        }
    }
}
