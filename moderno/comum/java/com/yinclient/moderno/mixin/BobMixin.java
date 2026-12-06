package com.yinclient.moderno.mixin;

import com.yinclient.moderno.core.Hooks;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Com a opção ligada, o balanço de andar fica só na mão, não na câmera. */
@Mixin(GameRenderer.class)
public class BobMixin {

    private boolean yin$hand;

    @Inject(method = "renderItemInHand", at = @At("HEAD"))
    private void yin$handStart(CallbackInfo info) {
        yin$hand = true;
    }

    @Inject(method = "renderItemInHand", at = @At("RETURN"))
    private void yin$handEnd(CallbackInfo info) {
        yin$hand = false;
    }

    @Inject(method = "bobView", at = @At("HEAD"), cancellable = true)
    private void yin$camera(CallbackInfo info) {
        if (!yin$hand && Hooks.minimalBobbing()) {
            info.cancel();
        }
    }
}
