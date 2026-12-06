package com.yinclient.moderno.mixin;

import com.yinclient.moderno.core.Hooks;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Esconde a textura azul sobre a tela debaixo d'água. */
@Mixin(ScreenEffectRenderer.class)
public class WaterMixin {

    @Inject(method = "renderWater", at = @At("HEAD"), cancellable = true)
    private static void yin$overlay(CallbackInfo info) {
        if (Hooks.hidesWaterOverlay()) {
            info.cancel();
        }
    }
}
