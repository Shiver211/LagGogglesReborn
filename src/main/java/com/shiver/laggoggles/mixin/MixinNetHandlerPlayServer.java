package com.shiver.laggoggles.mixin;

import com.shiver.laggoggles.target.TargetMonitor;
import com.shiver.laggoggles.target.TargetRecording;

import com.shiver.laggoggles.profiler.Samples;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.NetHandlerPlayServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(NetHandlerPlayServer.class)
abstract class MixinNetHandlerPlayServer {
    // The server connection ticks its player separately from WorldServer.tickPlayers.
    @WrapOperation(
            method = "update()V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/entity/player/EntityPlayerMP;onUpdateEntity()V"
            )
    )
    private void laggoggles$tickNetworkPlayer(EntityPlayerMP player, Operation<Void> original) {
        long start = Samples.beginWorld();
        TargetRecording target = TargetMonitor.object(player, false);
        try {
            original.call(player);
        } finally {
            TargetRecording.end(target);
            if (start != 0) {
                Samples.entity(start, player);
            }
        }
    }
}
