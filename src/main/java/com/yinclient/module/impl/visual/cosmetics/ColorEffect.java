package com.yinclient.module.impl.visual.cosmetics;

/** Movimento da cor de um cosmético. */
public final class ColorEffect {

    public static final String FIXED = "Fixa";
    public static final String PULSE = "Pulsar";
    public static final String TWO = "Duas cores";

    private static final long PULSE_MILLIS = 2200;
    private static final long TWO_MILLIS = 3200;

    private ColorEffect() {
    }

    /** A cor a desenhar no instante dado; {@code second} só vale para duas cores. */
    public static int apply(String effect, int base, int second, long millis) {
        if (PULSE.equals(effect)) {
            return Mesh.shade(base, 0.62F + 0.38F * wave(millis, PULSE_MILLIS));
        }
        if (TWO.equals(effect)) {
            return Mesh.blend(base, base & 0xFF000000 | second & 0x00FFFFFF, wave(millis, TWO_MILLIS));
        }
        return base;
    }

    /** Vai de 0 a 1 e volta, suavemente. */
    private static float wave(long millis, long period) {
        return 0.5F - 0.5F * (float) Math.cos(millis % period / (double) period * 2 * Math.PI);
    }
}
