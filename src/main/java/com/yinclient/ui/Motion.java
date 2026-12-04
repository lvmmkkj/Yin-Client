package com.yinclient.ui;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Transições curtas dos controles. O estado fica ligado ao objeto representado, e a
 * animação só começa quando o valor muda: abrir um menu não anima nada.
 */
public final class Motion {

    private static final long DURATION = 180000000L;
    private static final long PULSE = 450000000L;

    private static final class State {
        boolean on;
        boolean changed;
        float from;
        long start;
    }

    private static final Map<Object, State> STATES = new WeakHashMap<Object, State>();
    private static boolean enabled = true;

    private Motion() {
    }

    public static boolean isEnabled() {
        return enabled;
    }

    public static void setEnabled(boolean value) {
        enabled = value;
    }

    /** @return de 0 (desligado) a 1 (ligado), acompanhando a transição. */
    public static float progress(Object key, boolean on) {
        return progress(key, on, System.nanoTime());
    }

    static float progress(Object key, boolean on, long now) {
        State state = STATES.get(key);
        if (state == null) {
            state = new State();
            state.on = on;
            STATES.put(key, state);
        } else if (state.on != on) {
            state.from = value(state, now);
            state.on = on;
            state.changed = true;
            state.start = now;
        }
        return enabled ? value(state, now) : on ? 1 : 0;
    }

    /** @return 1 logo após uma mudança, caindo até 0; 0 se nada mudou há pouco. */
    public static float pulse(Object key) {
        return pulse(key, System.nanoTime());
    }

    static float pulse(Object key, long now) {
        State state = STATES.get(key);
        if (!enabled || state == null || !state.changed || now - state.start >= PULSE) {
            return 0;
        }
        return 1 - Math.max(0, now - state.start) / (float) PULSE;
    }

    private static float value(State state, long now) {
        float target = state.on ? 1 : 0;
        if (!state.changed) {
            return target;
        }
        float left = 1 - Math.max(0, Math.min(1, (now - state.start) / (float) DURATION));
        // Desacelera ao chegar.
        return target + (state.from - target) * left * left * left;
    }

    /** Cor ARGB entre duas, com {@code amount} de 0 a 1. */
    public static int mix(int from, int to, float amount) {
        float t = Math.max(0, Math.min(1, amount));
        int result = 0;
        for (int shift = 0; shift <= 24; shift += 8) {
            int a = from >>> shift & 0xFF;
            int b = to >>> shift & 0xFF;
            result |= Math.round(a + (b - a) * t) << shift;
        }
        return result;
    }

    /** A mesma cor com a opacidade multiplicada. */
    public static int fade(int argb, float amount) {
        int alpha = Math.round((argb >>> 24) * Math.max(0, Math.min(1, amount)));
        return argb & 0x00FFFFFF | alpha << 24;
    }
}
