package com.yinclient.mixin;

import com.mojang.authlib.GameProfile;
import com.yinclient.core.ClientCore;
import com.yinclient.skin.OfflineSkins;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** O rosto no Tab acompanha a skin escolhida no client, a própria ou a compartilhada. */
@Mixin(NetworkPlayerInfo.class)
public class MixinNetworkPlayerInfo {

    @Shadow
    @Final
    private GameProfile gameProfile;

    @Inject(method = "getLocationSkin", at = @At("HEAD"), cancellable = true)
    private void yinclient$skin(CallbackInfoReturnable<ResourceLocation> callback) {
        OfflineSkins skins = ClientCore.getInstance().getSkins();
        OfflineSkins.Look look = skins == null ? null : skins.override(gameProfile);
        if (look != null) {
            callback.setReturnValue(look.texture);
        }
    }
}
