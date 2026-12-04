package com.yinclient.module.impl.pvp;

/** Posições recentes do ponteiro do mouse, da mais nova para a mais antiga. */
final class StrokeTrail {

    private final float[] xs;
    private final float[] ys;
    private int size;
    private int head;

    StrokeTrail(int capacity) {
        xs = new float[capacity];
        ys = new float[capacity];
    }

    void add(float x, float y) {
        head = (head + 1) % xs.length;
        xs[head] = x;
        ys[head] = y;
        size = Math.min(xs.length, size + 1);
    }

    int size() {
        return size;
    }

    float x(int age) {
        return xs[(head - age + xs.length) % xs.length];
    }

    float y(int age) {
        return ys[(head - age + ys.length) % ys.length];
    }

    /**
     * Curva suave que passa pelos pontos dados (Catmull-Rom).
     *
     * @return quantos pontos foram escritos em {@code outX} e {@code outY}
     */
    static int smooth(float[] xs, float[] ys, int count, int steps, float[] outX, float[] outY) {
        if (count < 2) {
            return 0;
        }
        int written = 0;
        for (int i = 0; i + 1 < count; i++) {
            int before = Math.max(0, i - 1);
            int after = Math.min(count - 1, i + 2);
            for (int step = 0; step < steps; step++) {
                float t = step / (float) steps;
                outX[written] = curve(xs[before], xs[i], xs[i + 1], xs[after], t);
                outY[written] = curve(ys[before], ys[i], ys[i + 1], ys[after], t);
                written++;
            }
        }
        outX[written] = xs[count - 1];
        outY[written] = ys[count - 1];
        return written + 1;
    }

    private static float curve(float a, float b, float c, float d, float t) {
        return 0.5F * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t
                + (3 * b - a - 3 * c + d) * t * t * t);
    }

    /** Mantém o ponteiro dentro da área: um quadrado ou um círculo de raio 1. */
    static float[] limit(float x, float y, boolean round) {
        if (round) {
            float length = (float) Math.sqrt(x * x + y * y);
            return length <= 1 ? new float[]{x, y} : new float[]{x / length, y / length};
        }
        return new float[]{Math.max(-1, Math.min(1, x)), Math.max(-1, Math.min(1, y))};
    }
}
