package com.yinclient.moderno.mixin;

import com.yinclient.moderno.core.Hooks;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** O arquivo de opções guarda sempre as escolhas do jogador, não as trocas dos módulos. */
@Mixin(Options.class)
public class OptionsMixin {

    @Inject(method = "save", at = @At("HEAD"))
    private void yin$beforeSave(CallbackInfo info) {
        Hooks.beforeOptionsSave();
    }

    @Inject(method = "save", at = @At("RETURN"))
    private void yin$afterSave(CallbackInfo info) {
        Hooks.afterOptionsSave();
    }
}
