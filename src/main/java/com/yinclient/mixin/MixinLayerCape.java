package com.yinclient.mixin;

import com.yinclient.core.ClientCore;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.layers.LayerCape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Com uma capa do client vestida, a capa da conta sai da frente em vez de cobri-la. */
@Mixin(LayerCape.class)
public class MixinLayerCape {

    @Inject(method = "doRenderLayer(Lnet/minecraft/client/entity/AbstractClientPlayer;FFFFFFF)V",
            at = @At("HEAD"), cancellable = true)
    private void yinclient$replace(AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
                                   float partialTicks, float age, float headYaw, float headPitch, float scale,
                                   CallbackInfo callback) {
        if (ClientCore.getInstance().getCosmetics().replacesCape(player)) {
            callback.cancel();
        }
    }
}
