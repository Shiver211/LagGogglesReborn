package com.shiver.laggoggles.mixin;

import com.shiver.laggoggles.profiler.Samples;

import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftServer.class)
abstract class MixinMinecraftServer {
    @Inject(method = "tick()V", at = @At("TAIL"))
    private void laggoggles$countServerTick(CallbackInfo ci) {
        Samples.serverTick();
    }
}
