package com.shiver.laggoggles.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.shiver.laggoggles.target.TargetMonitor;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Chunk.class)
abstract class MixinChunk {
    @Shadow @Final private World world;

    // Catch removal followed by placement of the same block type within a single tick.
    @ModifyReturnValue(method = "setBlockState", at = @At("RETURN"))
    private IBlockState laggoggles$changed(IBlockState old, BlockPos pos, IBlockState state) {
        TargetMonitor monitor = world.isRemote ? TargetMonitor.CLIENT : TargetMonitor.SERVER;
        if (monitor.running() && old != null && old.getBlock() != state.getBlock()) monitor.replaced(world, pos);
        return old;
    }
}
