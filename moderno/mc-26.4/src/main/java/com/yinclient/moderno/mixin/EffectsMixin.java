package com.yinclient.moderno.mixin;

import com.yinclient.moderno.core.Hooks;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Some a lista de efeitos do jogo quando o PotionStatus está ligado, para não repetir os efeitos. */
/** Na 26.4 o HUD saiu da classe Gui para a Hud. */
@Mixin(Hud.class)
public class EffectsMixin {

    @Inject(method = "extractEffects", at = @At("HEAD"), cancellable = true)
    private void yin$replace(CallbackInfo info) {
        if (Hooks.hidesEffects()) {
            info.cancel();
        }
    }
}
