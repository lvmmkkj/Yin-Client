package com.yinclient.moderno.mixin;

import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Abre o método que acrescenta camadas ao desenho de um personagem. */
@Mixin(LivingEntityRenderer.class)
public interface LayerAdder {

    @Invoker("addLayer")
    boolean yin$addLayer(RenderLayer<?, ?> layer);
}
