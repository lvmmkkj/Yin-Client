package com.yinclient.module.impl.visual;

/** Limpa o miolo de uma textura quadrada de vidro, preservando a moldura. */
final class GlassPixels {

    private GlassPixels() {
    }

    /** @param keepPercent quanto da opacidade original do miolo é mantida. */
    static int[] clear(int[] pixels, int size, int keepPercent) {
        int border = Math.max(1, size / 16);
        int[] result = pixels.clone();
        for (int y = border; y < size - border; y++) {
            for (int x = border; x < size - border; x++) {
                int argb = result[y * size + x];
                int alpha = (argb >>> 24) * keepPercent / 100;
                result[y * size + x] = argb & 0x00FFFFFF | alpha << 24;
            }
        }
        return result;
    }
}
