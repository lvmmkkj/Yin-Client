package com.yinclient.moderno.mixin;

import com.yinclient.moderno.core.Hooks;
import net.minecraft.client.renderer.texture.TextureAtlas;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Deixa os módulos decidirem quando a água, a lava e o fogo trocam de quadro. */
@Mixin(TextureAtlas.class)
public class AnimationMixin {

    // Na 26.4 os quadros das animações avançam em cycleAnimationFrames.
    @Inject(method = "cycleAnimationFrames", at = @At("HEAD"), cancellable = true)
    private void yin$animations(CallbackInfo info) {
        if (!Hooks.allowsTextureAnimation()) {
            info.cancel();
        }
    }
}
