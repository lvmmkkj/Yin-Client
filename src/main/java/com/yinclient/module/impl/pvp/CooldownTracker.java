package com.yinclient.module.impl.pvp;

/**
 * Começa a contagem quando a quantidade de pérolas diminui logo depois de um uso. Clicar em
 * um baú com a pérola na mão, ou largá-la sem usar, não conta.
 */
public final class CooldownTracker {

    /** Prazo, em ticks, entre o clique e a pérola sair do inventário. */
    public static final int ARMED_TICKS = 10;

    private int armed;
    private int remaining;
    private int lastCount = -1;

    public void arm() {
        armed = ARMED_TICKS;
    }

    public void tick(int count, int duration) {
        if (remaining > 0) {
            remaining--;
        }
        if (armed > 0) {
            if (lastCount >= 0 && count < lastCount) {
                remaining = duration;
                armed = 0;
            } else {
                armed--;
            }
        }
        lastCount = count;
    }

    public int getRemaining() {
        return remaining;
    }

    public void reset() {
        armed = 0;
        remaining = 0;
        lastCount = -1;
    }
}
