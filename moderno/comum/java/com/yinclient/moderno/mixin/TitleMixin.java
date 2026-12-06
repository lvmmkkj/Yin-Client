package com.yinclient.moderno.mixin;

import com.yinclient.moderno.core.Hooks;
import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A tela inicial do client toma o lugar da do jogo assim que ela iria ser montada. */
@Mixin(TitleScreen.class)
public class TitleMixin {

    @Inject(method = "init", at = @At("HEAD"), cancellable = true)
    private void yin$replace(CallbackInfo callback) {
        if (Hooks.replacesTitle()) {
            callback.cancel();
        }
    }
}
