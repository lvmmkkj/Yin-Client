package com.yinclient.module.impl.visual;

/** Quanto a visão está aproximada: o ajuste pela roda e a transição entre os valores. */
public final class ZoomLevel {

    static final float MIN = 1.5F;
    static final float MAX = 30.0F;
    private static final float STEP = 1.25F;
    private static final float SPEED = 18.0F;
    /** Limite do intervalo entre quadros, para a transição não saltar depois de uma pausa. */
    private static final float LONGEST_FRAME = 0.05F;

    /** Escolhido pela roda enquanto a tecla está pressionada; zero usa o valor configurado. */
    private float chosen;
    private float current = 1.0F;
    private long lastNanos;

    public void scroll(int direction, float configured) {
        float from = chosen > 0 ? chosen : configured;
        chosen = Math.max(MIN, Math.min(MAX, direction > 0 ? from * STEP : from / STEP));
    }

    /** Divisor do campo de visão para este quadro; 1 significa sem aproximação. */
    public float update(boolean holding, float configured, boolean animated, long now) {
        float elapsed = Math.max(0, Math.min(LONGEST_FRAME, (now - lastNanos) / 1.0e9F));
        lastNanos = now;
        if (!holding) {
            chosen = 0;
        }
        float target = !holding ? 1.0F : chosen > 0 ? chosen : configured;
        if (animated) {
            current += (target - current) * Math.min(1.0F, elapsed * SPEED);
            if (Math.abs(target - current) < 0.01F) {
                current = target;
            }
        } else {
            current = target;
        }
        return current;
    }

    public void reset() {
        chosen = 0;
        current = 1.0F;
    }
}
