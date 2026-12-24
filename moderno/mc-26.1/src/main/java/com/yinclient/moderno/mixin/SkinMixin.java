package com.yinclient.moderno.mixin;

import com.yinclient.moderno.Pictures;
import com.yinclient.moderno.core.Hooks;
import com.yinclient.moderno.core.Picture;
import com.yinclient.skin.SkinLibrary;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.ClientAsset;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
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
            ClientAsset.Texture body = look == null ? original.body()
                    // Os dois iguais: só com o nome, o jogo procura "textures/<nome>.png", que não existe.
                    : new ClientAsset.ResourceTexture(Pictures.location((Picture) look.texture),
                            Pictures.location((Picture) look.texture));
            PlayerModelType model = look == null ? original.model()
                    : look.thin ? PlayerModelType.SLIM : PlayerModelType.WIDE;
            callback.setReturnValue(new PlayerSkin(body, bare ? null : original.cape(), original.elytra(), model,
                    original.secure()));
        }
    }
}
