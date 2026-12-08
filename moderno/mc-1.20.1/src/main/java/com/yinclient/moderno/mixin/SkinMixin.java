package com.yinclient.moderno.mixin;

import com.yinclient.moderno.Pictures;
import com.yinclient.moderno.core.Hooks;
import com.yinclient.moderno.core.Picture;
import com.yinclient.skin.SkinLibrary;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Veste a skin escolhida no client, a própria ou a compartilhada, em quem a tem. */
@Mixin(PlayerInfo.class)
public class SkinMixin {

    @Inject(method = "getSkinLocation", at = @At("RETURN"), cancellable = true)
    private void yin$skin(CallbackInfoReturnable<ResourceLocation> callback) {
        SkinLibrary.Look look = Hooks.skin(this);
        if (look != null) {
            callback.setReturnValue(Pictures.location((Picture) look.texture));
        }
    }

    @Inject(method = "getCapeLocation", at = @At("RETURN"), cancellable = true)
    private void yin$cape(CallbackInfoReturnable<ResourceLocation> callback) {
        if (Hooks.hidesCape(this)) {
            callback.setReturnValue(null);
        }
    }

    @Inject(method = "getModelName", at = @At("RETURN"), cancellable = true)
    private void yin$arms(CallbackInfoReturnable<String> callback) {
        SkinLibrary.Look look = Hooks.skin(this);
        if (look != null) {
            callback.setReturnValue(look.thin ? "slim" : "default");
        }
    }
}
