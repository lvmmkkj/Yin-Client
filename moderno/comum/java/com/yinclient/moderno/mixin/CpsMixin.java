package com.yinclient.moderno.mixin;

import com.yinclient.moderno.core.Hooks;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** O CPS Limiter descarta o clique antes de ele virar golpe ou uso. */
@Mixin(Minecraft.class)
public class CpsMixin {

    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void yin$attack(CallbackInfoReturnable<Boolean> callback) {
        if (!Hooks.allowsClick(0)) {
            callback.setReturnValue(false);
        }
    }

    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void yin$use(CallbackInfo callback) {
        if (!Hooks.allowsClick(1)) {
            callback.cancel();
        }
    }
}
