package com.yinclient.ui.menu;

/** Posições dos pontos do fundo animado, calculadas a partir do tempo: nada para guardar. */
public final class ParticleField {

    public static final float MARGIN = 24;

    private ParticleField() {
    }

    public static int count(int width, int height) {
        return Math.max(30, Math.min(84, width * height / 3600));
    }

    /** @return {x, y} do ponto no instante dado; ele sai de um lado e reaparece no outro. */
    public static float[] position(int index, long millis, int width, int height) {
        double seconds = millis % 3600000L / 1000.0;
        double speedX = (fraction(index * 0.3819660) - 0.5) * 9;
        double speedY = -(1.5 + fraction(index * 0.8191725) * 5);
        float spanX = width + 2 * MARGIN;
        float spanY = height + 2 * MARGIN;
        double x = fraction(index * 0.7548777) * spanX + seconds * speedX + Math.sin(seconds * 0.35 + index) * 6;
        double y = fraction(index * 0.5698403) * spanY + seconds * speedY;
        return new float[]{wrap(x, spanX) - MARGIN, wrap(y, spanY) - MARGIN};
    }

    /** Opacidade da ligação entre dois pontos: 1 juntos, 0 a partir de {@code reach}. */
    public static float link(float dx, float dy, float reach) {
        double distance = Math.sqrt(dx * dx + dy * dy);
        return distance >= reach ? 0 : (float) (1 - distance / reach);
    }

    private static double fraction(double value) {
        return value - Math.floor(value);
    }

    private static float wrap(double value, float span) {
        double result = value % span;
        return (float) (result < 0 ? result + span : result);
    }
}
