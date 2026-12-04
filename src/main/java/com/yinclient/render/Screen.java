package com.yinclient.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;

/** O tamanho da tela do jogo, recalculado só quando a janela ou a escala mudam. */
public final class Screen {

    private static ScaledResolution cached;
    private static int width;
    private static int height;
    private static int scale;
    private static boolean unicode;

    private Screen() {
    }

    public static ScaledResolution of(Minecraft mc) {
        if (cached == null || width != mc.displayWidth || height != mc.displayHeight
                || scale != mc.gameSettings.guiScale || unicode != mc.isUnicode()) {
            width = mc.displayWidth;
            height = mc.displayHeight;
            scale = mc.gameSettings.guiScale;
            unicode = mc.isUnicode();
            cached = new ScaledResolution(mc);
        }
        return cached;
    }
}
