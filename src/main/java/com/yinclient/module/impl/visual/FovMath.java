package com.yinclient.module.impl.visual;

/** Variações do campo de visão do jogo, recalculadas só com os efeitos escolhidos. */
public final class FovMath {

    private static final double SPRINT = 1.3;

    private FovMath() {
    }

    /**
     * @param speed    velocidade de movimento atual, já com corrida e poções
     * @param bowTicks há quantos ticks o arco está puxado, ou negativo sem arco
     * @return o multiplicador aplicado ao campo de visão
     */
    public static float effects(boolean flying, double speed, float walkSpeed, boolean sprinting, int bowTicks,
                         boolean keepFlight, boolean keepSprint, boolean keepPotions, boolean keepBow) {
        float result = flying && keepFlight ? 1.1F : 1.0F;
        if (walkSpeed > 0) {
            double plain = sprinting ? speed / SPRINT : speed;
            double effective = keepPotions ? plain : walkSpeed;
            if (sprinting && keepSprint) {
                effective *= SPRINT;
            }
            result *= (float) ((effective / walkSpeed + 1) / 2);
        }
        if (bowTicks >= 0 && keepBow) {
            float pulled = bowTicks / 20.0F;
            pulled = pulled > 1 ? 1 : pulled * pulled;
            result *= 1 - pulled * 0.15F;
        }
        return Float.isNaN(result) || Float.isInfinite(result) || result <= 0 ? 1.0F : result;
    }
}
