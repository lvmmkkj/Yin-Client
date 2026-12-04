package com.yinclient.mixin;

import com.yinclient.core.ClientCore;
import net.minecraft.client.particle.EffectRenderer;
import net.minecraft.client.particle.EntityFX;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(EffectRenderer.class)
public class MixinEffectRenderer {

    @Shadow
    private List<EntityFX>[][] fxLayers;

    @Inject(method = "addEffect", at = @At("HEAD"), cancellable = true)
    private void yinclient$limit(EntityFX effect, CallbackInfo ci) {
        int visible = 0;
        for (List<EntityFX>[] layer : fxLayers) {
            for (List<EntityFX> list : layer) {
                visible += list.size();
            }
        }
        if (!ClientCore.getInstance().getModules().allowParticle(visible)) {
            ci.cancel();
        }
    }
}
