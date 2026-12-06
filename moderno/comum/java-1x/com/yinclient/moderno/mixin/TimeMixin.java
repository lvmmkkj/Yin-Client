package com.yinclient.moderno.mixin;

import com.yinclient.moderno.core.Hooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net.minecraft.client.multiplayer.ClientLevel$ClientLevelData")
public class TimeMixin {

    @Inject(method = "getDayTime", at = @At("RETURN"), cancellable = true)
    private void yin$time(CallbackInfoReturnable<Long> info) {
        info.setReturnValue(Hooks.skyTime(info.getReturnValueJ()));
    }
}
