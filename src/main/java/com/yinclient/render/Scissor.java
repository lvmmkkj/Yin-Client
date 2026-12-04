package com.yinclient.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import java.nio.IntBuffer;

/**
 * Recorte em coordenadas lógicas. {@link #close()} devolve o estado anterior do OpenGL,
 * então use sempre em try-with-resources.
 */
public final class Scissor implements AutoCloseable {

    private final boolean wasEnabled;
    private final int previousX;
    private final int previousY;
    private final int previousWidth;
    private final int previousHeight;

    public Scissor(int x, int y, int width, int height) {
        this(x, y, width, height, new ScaledResolution(Minecraft.getMinecraft()).getScaleFactor());
    }

    /** @param scale pixels reais por unidade lógica, para telas com escala própria. */
    public Scissor(int x, int y, int width, int height, int scale) {
        Minecraft mc = Minecraft.getMinecraft();

        wasEnabled = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        IntBuffer box = BufferUtils.createIntBuffer(16);
        GL11.glGetInteger(GL11.GL_SCISSOR_BOX, box);
        previousX = box.get(0);
        previousY = box.get(1);
        previousWidth = box.get(2);
        previousHeight = box.get(3);

        // O OpenGL mede em pixels reais e a partir do canto inferior esquerdo.
        int left = x * scale;
        int bottom = mc.displayHeight - (y + height) * scale;
        int right = left + width * scale;
        int top = bottom + height * scale;
        if (wasEnabled) {
            left = Math.max(left, previousX);
            bottom = Math.max(bottom, previousY);
            right = Math.min(right, previousX + previousWidth);
            top = Math.min(top, previousY + previousHeight);
        }

        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(left, bottom, Math.max(0, right - left), Math.max(0, top - bottom));
    }

    @Override
    public void close() {
        GL11.glScissor(previousX, previousY, previousWidth, previousHeight);
        if (!wasEnabled) {
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
        }
    }
}
