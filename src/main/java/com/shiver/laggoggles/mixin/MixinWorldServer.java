package com.shiver.laggoggles.mixin;

import com.shiver.laggoggles.target.TargetMonitor;
import com.shiver.laggoggles.target.TargetRecording;

import com.shiver.laggoggles.extra.DirectTickHooks;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Random;

@Mixin(WorldServer.class)
abstract class MixinWorldServer {
    @WrapOperation(
            method = {
                    "tickUpdates(Z)Z",
                    "updateBlockTick(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/Block;II)V"
            },
            at = {
                    @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/block/Block;updateTick(Lnet/minecraft/world/World;"
                                    + "Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;"
                                    + "Ljava/util/Random;)V"
                    ),
                    // FFD replaces both vanilla calls; its static arguments include the block receiver.
                    @At(
                            value = "INVOKE",
                            target = "Lxy177/farmersfuturedelight/core/FFDGameplayHooks;"
                                    + "updateBlockTickWithWaterlogging(Lnet/minecraft/block/Block;"
                                    + "Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;"
                                    + "Lnet/minecraft/block/state/IBlockState;Ljava/util/Random;)V",
                            remap = false
                    )
            },
            require = 2
    )
    private void laggoggles$tickScheduledBlock(Block block, World world, BlockPos pos, IBlockState state, Random rand,
                                               Operation<Void> original) {
        long start = DirectTickHooks.beginBlock(block, world, pos);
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

    // Wrap the dispatch, not Block.updateTick: the default randomTick delegates to updateTick.
    @WrapOperation(
            method = "updateBlocks()V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/block/Block;randomTick(Lnet/minecraft/world/World;"
                            + "Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;"
                            + "Ljava/util/Random;)V"
            )
    )
    private void laggoggles$tickRandomBlock(Block block, World world, BlockPos pos, IBlockState state, Random rand,
                                            Operation<Void> original) {
        long start = DirectTickHooks.beginBlock(block, world, pos);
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
