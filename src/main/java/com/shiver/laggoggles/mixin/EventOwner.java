package com.shiver.laggoggles.mixin;

import net.minecraftforge.fml.common.ModContainer;
import net.minecraftforge.fml.common.eventhandler.ASMEventHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = ASMEventHandler.class, remap = false)
public interface EventOwner {
    @Accessor(value = "owner", remap = false)
    ModContainer laggoggles$owner();
}
