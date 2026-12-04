package com.yinclient.screenshot;

import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.DynamicTexture;

import java.awt.image.BufferedImage;

/** Miniatura de uma captura na placa de vídeo. Crie e libere na thread do jogo. */
public final class ShotTexture {

    public final int width;
    public final int height;
    private final DynamicTexture texture;

    public ShotTexture(BufferedImage image) {
        width = image.getWidth();
        height = image.getHeight();
        texture = new DynamicTexture(image);
    }

    /** Desenha dentro do retângulo, centrada e sem distorcer. */
    public void draw(int x, int y, int boxWidth, int boxHeight) {
        float scale = Math.min(boxWidth / (float) width, boxHeight / (float) height);
        int drawnWidth = Math.max(1, Math.round(width * scale));
        int drawnHeight = Math.max(1, Math.round(height * scale));
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.enableTexture2D();
        GlStateManager.bindTexture(texture.getGlTextureId());
        Gui.drawScaledCustomSizeModalRect(x + (boxWidth - drawnWidth) / 2, y + (boxHeight - drawnHeight) / 2, 0, 0,
                width, height, drawnWidth, drawnHeight, width, height);
    }

    public void release() {
        texture.deleteGlTexture();
    }
}
