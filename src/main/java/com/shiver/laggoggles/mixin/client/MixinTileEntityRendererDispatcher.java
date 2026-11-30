package com.shiver.laggoggles.mixin.client;

import com.shiver.laggoggles.target.TargetMonitor;
import com.shiver.laggoggles.target.TargetRecording;

import com.shiver.laggoggles.profiler.Samples;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.tileentity.TileEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Time individual renderer calls, inside Actinium's wrappers, not the later batch flush.
@Mixin(value = TileEntityRendererDispatcher.class, priority = 1100)
abstract class MixinTileEntityRendererDispatcher {
    @WrapOperation(
            method = "render(Lnet/minecraft/tileentity/TileEntity;DDDFIF)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/tileentity/TileEntitySpecialRenderer;"
                            + "render(Lnet/minecraft/tileentity/TileEntity;DDDFIF)V"
            )
    )
    private void laggoggles$renderTile(TileEntitySpecialRenderer<?> renderer, TileEntity tile, double x, double y,
                                       double z, float partialTicks, int destroyStage, float alpha,
                                       Operation<Void> original) {
        long start = Samples.beginFrame();
        TargetRecording target = TargetMonitor.object(tile, true);
        try {
            original.call(renderer, tile, x, y, z, partialTicks, destroyStage, alpha);
        } finally {
            TargetRecording.end(target);
            if (start != 0) {
                Samples.renderedTile(start, tile);
            }
        }
    }

    @WrapOperation(
            method = "render(Lnet/minecraft/tileentity/TileEntity;DDDFIF)V",
            at = @At(
                    value = "INVOKE",
                    remap = false,
                    target = "Lnet/minecraft/client/renderer/tileentity/TileEntitySpecialRenderer;"
                            + "renderTileEntityFast(Lnet/minecraft/tileentity/TileEntity;DDDFIF"
                            + "Lnet/minecraft/client/renderer/BufferBuilder;)V"
            )
    )
    private void laggoggles$renderFastTile(TileEntitySpecialRenderer<?> renderer, TileEntity tile, double x, double y,
                                           double z, float partialTicks, int destroyStage, float alpha,
                                           BufferBuilder buffer, Operation<Void> original) {
        long start = Samples.beginFrame();
        TargetRecording target = TargetMonitor.object(tile, true);
        try {
            original.call(renderer, tile, x, y, z, partialTicks, destroyStage, alpha, buffer);
        } finally {
            TargetRecording.end(target);
            if (start != 0) {
                Samples.renderedTile(start, tile);
            }
        }
    }
}
