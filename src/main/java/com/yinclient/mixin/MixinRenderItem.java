package com.yinclient.mixin;

import com.yinclient.module.impl.visual.GlintColorizer;
import net.minecraft.client.renderer.entity.RenderItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** A cor do brilho é fixa no jogo; o módulo troca. */
@Mixin(RenderItem.class)
public class MixinRenderItem {

    @ModifyArg(method = "renderEffect", index = 1, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/RenderItem;renderModel(Lnet/minecraft/client/resources/model/IBakedModel;I)V"))
    private int yinclient$glint(int color) {
        return GlintColorizer.color(color);
    }
}
