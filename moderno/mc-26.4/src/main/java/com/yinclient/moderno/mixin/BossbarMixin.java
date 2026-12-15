package com.yinclient.moderno.mixin;

import com.yinclient.moderno.core.Hooks;
import net.minecraft.client.gui.components.BossHealthOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BossHealthOverlay.class)
public class BossbarMixin {

    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void yin$replace(CallbackInfo info) {
        if (Hooks.hidesBossBar()) {
            info.cancel();
        }
    }
}
