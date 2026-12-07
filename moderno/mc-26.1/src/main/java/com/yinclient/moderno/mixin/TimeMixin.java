package com.yinclient.moderno.mixin;

import com.yinclient.moderno.core.Hooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Na 26.1 o tempo do mundo vem de ClientClockManager; o relógio interno não tem mais totalTicks. */
@Mixin(targets = "net.minecraft.client.ClientClockManager")
public class TimeMixin {

    @Inject(method = "getTotalTicks", at = @At("RETURN"), cancellable = true)
    private void yin$time(CallbackInfoReturnable<Long> info) {
        info.setReturnValue(Hooks.skyTime(info.getReturnValueJ()));
    }
}
