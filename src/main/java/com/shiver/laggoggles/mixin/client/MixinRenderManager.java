package com.shiver.laggoggles.mixin.client;

import com.shiver.laggoggles.target.TargetMonitor;
import com.shiver.laggoggles.target.TargetRecording;

import com.shiver.laggoggles.profiler.Samples;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Apply before Actinium so its outer wrappers can choose when to invoke the actual renderer.
@Mixin(value = RenderManager.class, priority = 1100)
abstract class MixinRenderManager {
    @WrapOperation(
            method = "renderEntity(Lnet/minecraft/entity/Entity;DDDFFZ)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/entity/Render;"
                            + "doRender(Lnet/minecraft/entity/Entity;DDDFF)V"
            )
    )
    private void laggoggles$renderEntity(Render<?> renderer, Entity entity, double x, double y, double z,
                                         float yaw, float partialTicks, Operation<Void> original) {
        long start = Samples.beginFrame();
        TargetRecording target = TargetMonitor.object(entity, true);
        try {
            original.call(renderer, entity, x, y, z, yaw, partialTicks);
        } finally {
            TargetRecording.end(target);
            if (start != 0) {
                Samples.renderedEntity(start, entity);
            }
        }
    }

    // These are separate passes in RenderManager.renderEntity; in 5.9 they were
    // inside the measured method as well. Some renderers drop either pass entirely.
    @WrapOperation(
            method = "renderEntity(Lnet/minecraft/entity/Entity;DDDFFZ)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/entity/Render;"
                            + "doRenderShadowAndFire(Lnet/minecraft/entity/Entity;DDDFF)V"
            ),
            require = 0
    )
    private void laggoggles$postRender(Render<?> renderer, Entity entity, double x, double y, double z,
                                       float yaw, float partialTicks, Operation<Void> original) {
        long start = Samples.beginFrame();
        TargetRecording target = TargetMonitor.object(entity, true);
        try {
            original.call(renderer, entity, x, y, z, yaw, partialTicks);
        } finally {
            TargetRecording.end(target);
            if (start != 0) {
                Samples.renderedEntity(start, entity);
            }
        }
    }

    @WrapOperation(
            method = "renderEntity(Lnet/minecraft/entity/Entity;DDDFFZ)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/entity/RenderManager;"
                            + "renderDebugBoundingBox(Lnet/minecraft/entity/Entity;DDDFF)V"
            ),
            require = 0
    )
    private void laggoggles$debugBox(RenderManager manager, Entity entity, double x, double y, double z,
                                     float yaw, float partialTicks, Operation<Void> original) {
        long start = Samples.beginFrame();
        TargetRecording target = TargetMonitor.object(entity, true);
        try {
            original.call(manager, entity, x, y, z, yaw, partialTicks);
        } finally {
            TargetRecording.end(target);
            if (start != 0) {
                Samples.renderedEntity(start, entity);
            }
        }
    }
}
