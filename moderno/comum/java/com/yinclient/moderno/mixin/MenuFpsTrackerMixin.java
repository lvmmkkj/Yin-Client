package com.yinclient.moderno.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A partir da 1.21.4 o limite dos menus vem deste controlador; antes dele a classe não existe e nada muda. */
@Pseudo
@Mixin(targets = "com.mojang.blaze3d.platform.FramerateLimitTracker")
public class MenuFpsTrackerMixin {

    @Inject(method = "getFramerateLimit", at = @At("RETURN"), cancellable = true, require = 0)
    private void yin$menuFps(CallbackInfoReturnable<Integer> info) {
        int limit = info.getReturnValueI();
        int unlocked = com.yinclient.moderno.core.Hooks.menuFps(limit);
        if (unlocked != limit) {
            info.setReturnValue(unlocked);
        }
    }
}
