package com.yinclient.moderno.mixin;

import com.yinclient.moderno.core.Hooks;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public class BlockOutlineMixin {

    /** Na 26.1 o contorno do bloco é montado em extractBlockOutline; o nome antigo sumiu. */
    @Inject(method = "extractBlockOutline", at = @At("HEAD"), cancellable = true)
    private void yin$replace(CallbackInfo info) {
        if (Hooks.replacesBlockOutline()) {
            info.cancel();
        }
    }
}
