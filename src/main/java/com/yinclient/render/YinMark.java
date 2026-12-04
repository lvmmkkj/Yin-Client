package com.yinclient.render;

import net.minecraft.client.renderer.GlStateManager;

import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Rectangle2D;

/** O símbolo do client, com bordas suaves em qualquer escala. */
public final class YinMark {

    /** Tamanho ao lado de um texto, em unidades da tela. */
    public static final int SIZE = 8;

    /** O disco inteiro, pintado com a cor escura. */
    static final SmoothIcon DISC = new SmoothIcon(g -> g.fill(circle(8, 8, 8)));
    /** A metade clara, por cima do disco. */
    static final SmoothIcon LIGHT = new SmoothIcon(g -> g.fill(light(8, 8, 8)));

    private YinMark() {
    }

    private static Ellipse2D circle(double x, double y, double radius) {
        return new Ellipse2D.Double(x - radius, y - radius, radius * 2, radius * 2);
    }

    /** A forma clara de um símbolo com o centro e o raio dados. */
    static Area light(double x, double y, double radius) {
        Area shape = new Area(circle(x, y, radius));
        shape.intersect(new Area(new Rectangle2D.Double(x - radius, y - radius, radius, radius * 2)));
        shape.add(new Area(circle(x, y - radius / 2, radius / 2)));
        shape.subtract(new Area(circle(x, y + radius / 2, radius / 2)));
        shape.subtract(new Area(circle(x, y - radius / 2, radius * 0.17)));
        shape.add(new Area(circle(x, y + radius / 2, radius * 0.17)));
        return shape;
    }

    /** Ocupa {@link #SIZE} unidades a partir de (x, y). */
    public static void draw(int x, int y, int light, int dark) {
        DISC.draw(x, y, SIZE, dark);
        LIGHT.draw(x, y, SIZE, light);
        GlStateManager.disableBlend();
    }
}
