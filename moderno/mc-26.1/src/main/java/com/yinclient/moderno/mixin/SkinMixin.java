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
        if (look != null) {
            PlayerSkin original = callback.getReturnValue();
            ClientAsset.Texture body = new ClientAsset.ResourceTexture(Pictures.location((Picture) look.texture));
            callback.setReturnValue(new PlayerSkin(body, original.cape(), original.elytra(),
                    look.thin ? PlayerModelType.SLIM : PlayerModelType.WIDE, original.secure()));
        }
    }
}
