package com.yinclient.moderno.module;

/** Conversões do giro do jogo, em que 0 aponta para o sul. */
final class Compass {

    private static final String[] NAMES = {"Sul", "Oeste", "Norte", "Leste"};

    private Compass() {
    }

    static String name(float yaw) {
        return NAMES[Math.floorMod(Math.round(yaw / 90.0F), 4)];
    }

    /** Rumo em graus, de 0 (norte) a 360. */
    static float heading(float yaw) {
        float heading = (yaw + 180) % 360;
        return heading < 0 ? heading + 360 : heading;
    }

    /** Diferença entre dois rumos, de -180 a 180. */
    static float delta(float angle, float heading) {
        float delta = (angle - heading) % 360;
        if (delta >= 180) {
            delta -= 360;
        } else if (delta < -180) {
            delta += 360;
        }
        return delta;
    }
}
