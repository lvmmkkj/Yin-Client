package com.yinclient.moderno.mixin;

import com.yinclient.moderno.core.Hooks;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public class ScrollMixin {

    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
    private void yin$scroll(long window, double horizontal, double vertical, CallbackInfo info) {
        if (Hooks.scroll(vertical)) {
            info.cancel();
        }
    }
}
