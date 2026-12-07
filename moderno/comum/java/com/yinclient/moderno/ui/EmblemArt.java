package com.yinclient.moderno.ui;

import com.yinclient.moderno.core.Picture;
import com.yinclient.moderno.core.Platform;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Arc2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

/**
 * Traços do símbolo (anéis, arco que gira e a borda da marca), pintados em alta resolução com
 * antialias. Desenhar círculos com retângulos deixava tudo serrilhado.
 */
final class EmblemArt {

    /** Pixels da imagem por unidade da interface. */
    private static final int SUPER = 4;

    /** Lado da imagem, em unidades da interface; ela é centrada no símbolo. */
    final int size;
    final Picture rings;
    final Picture arc;
    final Picture rim;

    private EmblemArt(int size, Picture rings, Picture arc, Picture rim) {
        this.size = size;
        this.rings = rings;
        this.arc = arc;
        this.rim = rim;
    }

    /** Os traços para um símbolo de raio {@code radius}, com o arco na cor de destaque. */
    static EmblemArt create(Platform platform, float radius, int accent) throws IOException {
        int size = (int) Math.ceil(radius * 1.62F * 2) + 6;
        float c = size / 2.0F;
        Picture rings = paint(platform, size, g -> {
            band(g, c, radius * 1.32F - 0.5F, radius * 1.32F + 0.5F, 0, 360, 0x28FFFFFF);
            band(g, c, radius * 1.62F - 0.5F, radius * 1.62F + 0.5F, 0, 360, 0x14FFFFFF);
        });
        // Arco de 70 graus começando na direita, no sentido horário (Java conta o ângulo ao contrário).
        Picture arc = paint(platform, size, g -> band(g, c, radius * 1.31F, radius * 1.34F + 1, 0, -70,
                0xB0000000 | accent & 0x00FFFFFF));
        float width = Math.max(0.7F, radius * 0.022F);
        Picture rim = paint(platform, size, g -> band(g, c, radius - width, radius, -92, -176, 0x50FFFFFF));
        return new EmblemArt(size, rings, arc, rim);
    }

    /** Solta as imagens na interface do jogo. */
    void release() {
        rings.release();
        arc.release();
        rim.release();
    }

    /** Faixa circular entre dois raios, de {@code start} por {@code extent} graus (sentido anti-horário no Java). */
    private static void band(Graphics2D g, float c, float inner, float outer, double start, double extent, int argb) {
        float mid = (inner + outer) / 2;
        float thick = outer - inner;
        g.setColor(new Color(argb, true));
        g.setStroke(new BasicStroke(thick, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
        g.draw(new Arc2D.Double(c - mid, c - mid, 2 * mid, 2 * mid, start, extent, Arc2D.OPEN));
    }

    private interface Painter {
        void paint(Graphics2D g);
    }

    private static Picture paint(Platform platform, int size, Painter painter) throws IOException {
        BufferedImage image = new BufferedImage(size * SUPER, size * SUPER, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.scale(SUPER, SUPER);
        painter.paint(g);
        g.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return platform.picture(out.toByteArray());
    }
}
