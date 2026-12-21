package com.yinclient.render;

import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.font.TextAttribute;
import java.awt.font.TextLayout;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;

/**
 * O nome "YIN CLIENT" da tela inicial, desenhado do contorno das letras no tamanho exato em que
 * aparece: ampliar o texto comum deixava as letras borradas e com espaços desiguais.
 */
public final class Wordmark {

    private static final String TEXT = "YIN CLIENT";

    private Wordmark() {
    }

    /** Preenche a largura de um quadro de {@code side} unidades, centrado na altura, na cor atual. */
    public static void paint(Graphics2D g, double side) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        Font font = font().deriveFont(Collections.singletonMap(TextAttribute.TRACKING, 0.14F)).deriveFont(100.0F);
        Shape letters = new TextLayout(TEXT, font, g.getFontRenderContext()).getOutline(null);
        Rectangle2D bounds = letters.getBounds2D();
        double scale = side / bounds.getWidth();
        AffineTransform fit = AffineTransform.getTranslateInstance(side / 2, side / 2);
        fit.scale(scale, scale);
        fit.translate(-bounds.getCenterX(), -bounds.getCenterY());
        g.fill(fit.createTransformedShape(letters));
    }

    private static Font font() {
        try (InputStream in = Wordmark.class.getResourceAsStream("/assets/yinclient/font/Poppins-SemiBold.ttf")) {
            if (in != null) {
                return Font.createFont(Font.TRUETYPE_FONT, in);
            }
        } catch (IOException | FontFormatException e) {
            System.err.println("[Yin Client] Fonte do nome indisponível: " + e.getMessage());
        }
        return new Font(Font.SANS_SERIF, Font.BOLD, 1);
    }
}
