package com.shiver.laggoggles.mixin;

import com.shiver.laggoggles.profiler.Samples;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraftforge.fml.common.eventhandler.ASMEventHandler;
import net.minecraftforge.fml.common.eventhandler.Event;
import net.minecraftforge.fml.common.eventhandler.IEventListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.Consumer;

@Mixin(value = ASMEventHandler.class, remap = false)
abstract class MixinASMEventHandler {
    // The Forge and Cleanroom layouts expose different call sites; only one matches.
    // Forge checks both cancellation and the generic event type before this call.
    @WrapOperation(
            method = "invoke(Lnet/minecraftforge/fml/common/eventhandler/Event;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraftforge/fml/common/eventhandler/IEventListener;"
                            + "invoke(Lnet/minecraftforge/fml/common/eventhandler/Event;)V"
            ),
            remap = false,
            require = 0,
            expect = 0
    )
    private void laggoggles$invokeSubscriber(IEventListener subscriber, Event event, Operation<Void> original) {
        long start = Samples.beginEvent();
        try {
            original.call(subscriber, event);
        } finally {
            if (start != 0) {
                Samples.event(start, (ASMEventHandler) (Object) this, event);
            }
        }
    }

    // Cleanroom wraps the raw subscriber in a generic filter. Wrap the raw delegate once at
    // registration, inside both filters, so rejected posts do not run a timing hook at all.
    @ModifyExpressionValue(
            method = "<init>(Ljava/lang/Object;Ljava/lang/reflect/Method;"
                    + "Lnet/minecraftforge/fml/common/ModContainer;Z)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraftforge/fml/common/eventhandler/EventListenerFactory;"
                            + "createRawListener(Ljava/lang/reflect/Method;ZLjava/lang/Object;)"
                            + "Ljava/util/function/Consumer;"
            ),
            remap = false,
            require = 0,
            expect = 0
    )
    private Consumer<Event> laggoggles$wrapRawSubscriber(Consumer<Event> subscriber) {
        ASMEventHandler handler = (ASMEventHandler) (Object) this;
        return event -> {
            long start = Samples.beginEvent();
            try {
                subscriber.accept(event);
            } finally {
                if (start != 0) {
                    Samples.event(start, handler, event);
                }
            }
        };
    }
}
