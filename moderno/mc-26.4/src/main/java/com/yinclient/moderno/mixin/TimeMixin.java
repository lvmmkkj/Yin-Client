package com.yinclient.moderno.mixin;

import com.yinclient.moderno.core.Hooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Na 26.4 cada relógio do mundo responde o próprio tempo em ClientClockInstance.totalTicks. */
@Mixin(targets = "net.minecraft.client.ClientClockManager$ClientClockInstance")
public class TimeMixin {

    @Inject(method = "totalTicks", at = @At("RETURN"), cancellable = true)
    private void yin$time(CallbackInfoReturnable<Long> info) {
        info.setReturnValue(Hooks.skyTime(info.getReturnValueJ()));
    }
}
