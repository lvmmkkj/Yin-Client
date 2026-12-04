package com.yinclient.core;

import org.apache.logging.log4j.Logger;
import org.lwjgl.opengl.Display;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;

/** Troca o ícone da janela pelo do Yin Client. Se algo falhar, o ícone do jogo continua. */
final class WindowIcon {

    private static final String[] SIZES = {"16x16", "32x32"};

    private WindowIcon() {
    }

    static void apply(Logger logger) {
        try {
            ByteBuffer[] icons = new ByteBuffer[SIZES.length];
            for (int i = 0; i < SIZES.length; i++) {
                icons[i] = read("/assets/yinclient/icons/icon_" + SIZES[i] + ".png");
            }
            Display.setIcon(icons);
        } catch (Exception e) {
            logger.warn("Não foi possível aplicar o ícone da janela", e);
        }
    }

    /** PNG para RGBA, o formato que o LWJGL espera. */
    private static ByteBuffer read(String path) throws IOException {
        InputStream in = WindowIcon.class.getResourceAsStream(path);
        if (in == null) {
            throw new IOException("Ícone não encontrado: " + path);
        }
        BufferedImage image;
        try {
            image = ImageIO.read(in);
        } finally {
            in.close();
        }
        int width = image.getWidth();
        int height = image.getHeight();
        int[] argb = image.getRGB(0, 0, width, height, null, 0, width);
        ByteBuffer buffer = ByteBuffer.allocate(argb.length * 4);
        for (int pixel : argb) {
            buffer.put((byte) (pixel >> 16)).put((byte) (pixel >> 8)).put((byte) pixel).put((byte) (pixel >>> 24));
        }
        buffer.flip();
        return buffer;
    }
}
