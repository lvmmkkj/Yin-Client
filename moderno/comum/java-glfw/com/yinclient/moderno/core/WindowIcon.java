package com.yinclient.moderno.core;

import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWImage;
import org.lwjgl.system.MemoryUtil;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;

/** O ícone do Yin na janela, como no 1.8.9. */
final class WindowIcon {

    private static final String[] SIZES = {"16x16", "32x32"};

    private WindowIcon() {
    }

    static void apply() {
        // Sem contexto OpenGL (Vulkan) não há como achar a janela: fica o ícone do jogo.
        long window = GLFW.glfwGetCurrentContext();
        if (window == 0) {
            return;
        }
        ByteBuffer[] pixels = new ByteBuffer[SIZES.length];
        try (GLFWImage.Buffer icons = GLFWImage.malloc(SIZES.length)) {
            for (int i = 0; i < SIZES.length; i++) {
                try (InputStream in = WindowIcon.class.getResourceAsStream(
                        "/assets/yinclient/icons/icon_" + SIZES[i] + ".png")) {
                    if (in == null) {
                        return;
                    }
                    BufferedImage image = ImageIO.read(in);
                    int width = image.getWidth();
                    int height = image.getHeight();
                    pixels[i] = MemoryUtil.memAlloc(width * height * 4);
                    for (int argb : image.getRGB(0, 0, width, height, null, 0, width)) {
                        pixels[i].put((byte) (argb >> 16)).put((byte) (argb >> 8)).put((byte) argb)
                                .put((byte) (argb >>> 24));
                    }
                    pixels[i].flip();
                    icons.position(i).width(width).height(height).pixels(pixels[i]);
                }
            }
            GLFW.glfwSetWindowIcon(window, icons.position(0));
        } catch (IOException | RuntimeException e) {
            System.err.println("[Yin Client] Ícone da janela não aplicado: " + e.getMessage());
        } finally {
            for (ByteBuffer buffer : pixels) {
                if (buffer != null) {
                    MemoryUtil.memFree(buffer);
                }
            }
        }
    }
}
