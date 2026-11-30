package com.shiver.laggoggles.mixin.client;

import com.shiver.laggoggles.profiler.Samples;
import com.shiver.laggoggles.target.TargetMonitor;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.EntityRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderer.class)
abstract class MixinEntityRenderer {
    @Shadow
    @Final
    private Minecraft mc;

    // The renderer's normal exit occurs once per redraw, not once per world pass, game loop
    // or buffer swap. Celeritas Extra can cancel at HEAD when keeping the previous frame.
    @Inject(method = "updateCameraAndRender(FJ)V", at = @At("TAIL"))
    private void laggoggles$countDrawnFrame(float partialTicks, long nanoTime, CallbackInfo ci) {
        if (!mc.skipRenderWorld) {
            Samples.frame();
            TargetMonitor.CLIENT.frame();
        }
    }
}
