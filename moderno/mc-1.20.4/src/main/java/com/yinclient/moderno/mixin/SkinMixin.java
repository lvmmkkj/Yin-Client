package com.yinclient.moderno.mixin;

import com.yinclient.moderno.Pictures;
import com.yinclient.moderno.core.Hooks;
import com.yinclient.moderno.core.Picture;
import com.yinclient.skin.SkinLibrary;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Veste a skin escolhida no client, a própria ou a compartilhada, em quem a tem. */
@Mixin(PlayerInfo.class)
public class SkinMixin {

    @Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
    private void yin$skin(CallbackInfoReturnable<PlayerSkin> callback) {
        SkinLibrary.Look look = Hooks.skin(this);
        boolean bare = Hooks.hidesCape(this);
        if (look != null || bare) {
            PlayerSkin original = callback.getReturnValue();
            callback.setReturnValue(new PlayerSkin(
                    look == null ? original.texture() : Pictures.location((Picture) look.texture),
                    original.textureUrl(), bare ? null : original.capeTexture(), original.elytraTexture(),
                    look == null ? original.model() : look.thin ? PlayerSkin.Model.SLIM : PlayerSkin.Model.WIDE,
                    original.secure()));
        }
    }
}
