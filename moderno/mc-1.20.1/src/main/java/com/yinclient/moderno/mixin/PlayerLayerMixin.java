package com.yinclient.moderno.mixin;

import com.yinclient.moderno.game.CosmeticLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Veste os cosméticos do client em cada modelo de jogador do jogo. */
@Mixin(PlayerRenderer.class)
public abstract class PlayerLayerMixin {

    @Inject(method = "<init>", at = @At("RETURN"))
    @SuppressWarnings({"rawtypes", "unchecked"})
    private void yin$layer(EntityRendererProvider.Context context, boolean slim, CallbackInfo callback) {
        ((LayerAdder) (Object) this).yin$addLayer(new CosmeticLayer((net.minecraft.client.renderer.entity.player.PlayerRenderer) (Object) this));
    }
}
