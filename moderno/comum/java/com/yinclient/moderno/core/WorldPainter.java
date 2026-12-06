package com.yinclient.moderno.core;

/** Desenho dentro do mundo, em coordenadas do mundo e sempre escondido pelo que estiver na frente. */
public interface WorldPainter {

    /** Arestas de uma caixa dada por mínimos e máximos. */
    void box(double[] box, int argb, float width);

    /** Faces de uma caixa. */
    void fill(double[] box, int argb);

    void line(double x0, double y0, double z0, double x1, double y1, double z1, int argb, float width);
}
