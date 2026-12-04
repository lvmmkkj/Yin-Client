package com.yinclient.render;

/**
 * Limites de desenho do mundo, lidos pelos mixins em caminhos muito quentes. Os valores
 * neutros deixam o jogo exatamente como é.
 */
public final class RenderBudget {

    /** Raio, em blocos, dos pedaços desenhados; 0 não limita. */
    public static int radius;
    /** Fração do tempo por quadro dada à reconstrução de pedaços. */
    public static float chunkWork = 1.0F;

    private RenderBudget() {
    }

    public static void reset() {
        radius = 0;
        chunkWork = 1.0F;
    }

    /** @return verdadeiro se um pedaço com esse centro deve ser desenhado. */
    public static boolean draws(double centerX, double centerZ, double viewerX, double viewerZ) {
        // A folga de um pedaço garante que nada dentro do raio fique faltando.
        double limit = radius + 16;
        return radius <= 0 || Math.abs(centerX - viewerX) <= limit && Math.abs(centerZ - viewerZ) <= limit;
    }
}
