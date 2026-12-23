package com.yinclient.module.impl.visual.cosmetics;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayDeque;
import java.util.Arrays;

/**
 * Guarda as peças de um cosmético já posicionadas, no espaço da camada que as desenha. Assim o
 * desenho é o mesmo em todas as versões e cada uma só precisa enviar os vértices ao jogo.
 */
public final class Recorder implements Pen {

    private final ArrayDeque<Matrix4f> stack = new ArrayDeque<>();
    private final Vector3f point = new Vector3f();
    private Matrix4f current = new Matrix4f();
    private float[] positions = new float[12 * 256];
    private int[] colors = new int[256];
    private int count;

    public void push() {
        stack.push(new Matrix4f(current));
    }

    public void pop() {
        current = stack.pop();
    }

    public void translate(double x, double y, double z) {
        current.translate((float) x, (float) y, (float) z);
    }

    /** Gira em graus em torno do eixo, como o OpenGL antigo. */
    public void rotate(double degrees, double x, double y, double z) {
        current.rotate((float) Math.toRadians(degrees), (float) x, (float) y, (float) z);
    }

    public void scale(double x, double y, double z) {
        current.scale((float) x, (float) y, (float) z);
    }

    /** Quatro vértices {x, y, z} em blocos, de uma cor só. */
    public void quad(int argb, double... p) {
        if (count == colors.length) {
            colors = Arrays.copyOf(colors, count * 2);
            positions = Arrays.copyOf(positions, positions.length * 2);
        }
        for (int i = 0; i < 4; i++) {
            current.transformPosition((float) p[i * 3], (float) p[i * 3 + 1], (float) p[i * 3 + 2], point);
            positions[count * 12 + i * 3] = point.x;
            positions[count * 12 + i * 3 + 1] = point.y;
            positions[count * 12 + i * 3 + 2] = point.z;
        }
        colors[count++] = argb;
    }

    public int quads() {
        return count;
    }

    /** Os vértices do quadrilátero {@code index}, doze números. */
    public float[] positions() {
        return positions;
    }

    public int color(int index) {
        return colors[index];
    }

    public boolean isEmpty() {
        return count == 0;
    }
}
