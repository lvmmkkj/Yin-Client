package com.yinclient.mixin;

import com.yinclient.core.ClientCore;
import com.yinclient.skin.OfflineSkins;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Em contas offline, o próprio jogador veste a skin escolhida no client. */
@Mixin(AbstractClientPlayer.class)
public class MixinAbstractClientPlayer {

    @Inject(method = "getLocationSkin()Lnet/minecraft/util/ResourceLocation;", at = @At("HEAD"), cancellable = true)
    private void yinclient$skin(CallbackInfoReturnable<ResourceLocation> callback) {
        OfflineSkins.Look look = yinclient$look();
        if (look != null) {
            callback.setReturnValue(look.texture);
        }
    }

    @Inject(method = "getSkinType", at = @At("HEAD"), cancellable = true)
    private void yinclient$arms(CallbackInfoReturnable<String> callback) {
        OfflineSkins.Look look = yinclient$look();
        if (look != null) {
            callback.setReturnValue(look.type());
        }
    }

    private OfflineSkins.Look yinclient$look() {
        OfflineSkins skins = ClientCore.getInstance().getSkins();
        if (skins == null || (Object) this != Minecraft.getMinecraft().thePlayer) {
            return null;
        }
        return skins.override(Minecraft.getMinecraft().getSession().getUsername());
    }
}
