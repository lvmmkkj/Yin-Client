package com.yinclient.mixin;

import com.yinclient.core.ClientCore;
import net.minecraft.client.renderer.texture.TextureMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TextureMap.class)
public class MixinTextureMap {

    @Inject(method = "updateAnimations", at = @At("HEAD"), cancellable = true)
    private void yinclient$animations(CallbackInfo ci) {
        ClientCore core = ClientCore.getInstance();
        if (core != null && core.getModules() != null && !core.getModules().allowTextureAnimation()) {
            ci.cancel();
        }
    }
}
