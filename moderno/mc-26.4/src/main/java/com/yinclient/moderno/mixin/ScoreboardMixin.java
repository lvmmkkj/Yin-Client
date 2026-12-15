package com.yinclient.moderno.mixin;

import com.yinclient.moderno.core.Hooks;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Na 26.4 o HUD saiu da classe Gui para a Hud. */
@Mixin(Hud.class)
public class ScoreboardMixin {

    @Inject(method = "displayScoreboardSidebar", at = @At("HEAD"), cancellable = true)
    private void yin$replace(CallbackInfo info) {
        if (Hooks.hidesScoreboard()) {
            info.cancel();
        }
    }
}
