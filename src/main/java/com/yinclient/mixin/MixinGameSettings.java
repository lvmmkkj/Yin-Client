package com.yinclient.mixin;

import com.yinclient.core.ClientCore;
import net.minecraft.client.settings.GameSettings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Faz o options.txt guardar as escolhas do jogador, não as trocas temporárias dos módulos. */
@Mixin(GameSettings.class)
public class MixinGameSettings {

    @Inject(method = "saveOptions", at = @At("HEAD"))
    private void yinclient$beforeSave(CallbackInfo ci) {
        ClientCore.getInstance().getModules().beforeOptionsSave();
    }

    @Inject(method = "saveOptions", at = @At("RETURN"))
    private void yinclient$afterSave(CallbackInfo ci) {
        ClientCore.getInstance().getModules().afterOptionsSave();
    }
}
