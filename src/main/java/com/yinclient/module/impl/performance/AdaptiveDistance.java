package com.yinclient.module.impl.performance;

/**
 * Escolhe quantos pedaços desenhar a partir do FPS. Desce rápido quando o jogo pesa e só
 * sobe depois de várias medições folgadas, para a borda não ficar oscilando.
 */
public final class AdaptiveDistance {

    static final int CALM_SAMPLES = 3;

    private int current = -1;
    private int calm;

    public int update(int fps, int target, int minimum, int maximum) {
        int floor = Math.min(minimum, maximum);
        if (current < 0) {
            current = maximum;
        }
        if (fps < target * 85 / 100) {
            current -= fps < target / 2 ? 2 : 1;
            calm = 0;
        } else if (fps >= target * 105 / 100) {
            if (++calm >= CALM_SAMPLES) {
                current++;
                calm = 0;
            }
        } else {
            calm = 0;
        }
        current = Math.max(floor, Math.min(maximum, current));
        return current;
    }

    public void reset() {
        current = -1;
        calm = 0;
    }
}
