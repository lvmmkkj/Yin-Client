package com.yinclient.moderno.core;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.ItemRenderer;

/** Descarta a textura do brilho; o jogo a carrega de novo no próximo desenho. */
public final class GlintReload {

    private GlintReload() {
    }

    public static void run() {
        Minecraft.getInstance().getTextureManager().release(ItemRenderer.ENCHANTED_GLINT_ITEM);
    }
}
