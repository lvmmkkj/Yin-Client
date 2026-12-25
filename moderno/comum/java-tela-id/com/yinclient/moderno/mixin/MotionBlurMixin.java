package com.yinclient.moderno.mixin;

import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** O jogo só troca o efeito de tela por dentro; o Motion Blur usa o mesmo caminho. */
@Mixin(GameRenderer.class)
public interface MotionBlurMixin {

    @Invoker("setPostEffect")
    void yin$load(ResourceLocation effect);
}
