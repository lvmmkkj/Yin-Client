package com.yinclient.moderno.ui;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.moderno.core.Picture;
import com.yinclient.moderno.core.Platform;
import com.yinclient.render.Theme;
import com.yinclient.render.Wordmark;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

/** Fundo das telas do client fora de um mundo (a paisagem do client 1.8.9) e a marca. */
public final class MenuBackground {

    static final int BORDER = 0x1CFFFFFF;
    private static final float RATIO = 16.0F / 9.0F;
    private static final int DARK = 0xFF0B0E15;
    private static final int LOGO_SIZE = 192;

    private static Picture landscape;
    private static boolean landscapeFailed;
    private static Picture mark;
    private static int markAccent;
    private static Picture name;
    private static int nameSize;

    private MenuBackground() {
    }

    public static void draw(Platform platform, Canvas canvas, int width, int height, int mouseX, int mouseY) {
        canvas.fill(0, 0, width, height, DARK);
        Picture picture = landscape(platform);
        if (picture != null) {
            // Cobre a janela sem esticar; o que sobra fica para fora da tela.
            int wide = Math.max(width, (int) Math.ceil(height * RATIO));
            int tall = Math.max(height, (int) Math.ceil(width / RATIO));
            canvas.picture(picture, (width - wide) / 2, (height - tall) / 2, wide, tall);
        }
        int middle = height * 2 / 5;
        canvas.gradient(0, 0, width, middle, 0x990A1026, 0x40101A3C);
        canvas.gradient(0, middle, width, height - middle, 0x40101A3C, 0xE0080B14);
    }

    private static Picture landscape(Platform platform) {
        if (landscape == null && !landscapeFailed && platform != null) {
            try (InputStream in = MenuBackground.class.getResourceAsStream("/assets/yinclient/textures/menu.jpg")) {
                landscape = platform.picture(png(ImageIO.read(in)));
            } catch (IOException | RuntimeException e) {
                landscapeFailed = true;
                System.err.println("[Yin Client] Fundo do menu indisponível: " + e.getMessage());
            }
        }
        return landscape;
    }

    /** O símbolo yin-yang na cor de destaque. */
    public static void logo(Platform platform, Canvas canvas, int x, int y, int radius) {
        if (mark == null || markAccent != Theme.ACCENT) {
            try {
                Picture fresh = platform.picture(png(paint(Theme.ACCENT)));
                if (mark != null) {
                    mark.release();
                }
                mark = fresh;
                markAccent = Theme.ACCENT;
            } catch (IOException | RuntimeException e) {
                System.err.println("[Yin Client] Não foi possível desenhar a marca: " + e.getMessage());
                return;
            }
        }
        canvas.picture(mark, x - radius, y - radius, 2 * radius, 2 * radius);
    }

    private static BufferedImage paint(int accent) {
        BufferedImage image = new BufferedImage(LOGO_SIZE, LOGO_SIZE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.scale(LOGO_SIZE / 64.0, LOGO_SIZE / 64.0);
        java.awt.Color light = new java.awt.Color(accent, false);
        java.awt.Color dark = new java.awt.Color(DARK, false);
        disc(g, 32, 32, 31, light);
        disc(g, 32, 32, 29, dark);
        g.setColor(light);
        g.fill(new Arc2D.Double(3, 3, 58, 58, 90, -180, Arc2D.PIE));
        disc(g, 32, 46.5, 14.5, light);
        disc(g, 32, 17.5, 14.5, dark);
        disc(g, 32, 17, 4.5, light);
        disc(g, 32, 47, 4.5, dark);
        g.dispose();
        return image;
    }

    private static void disc(Graphics2D g, double x, double y, double radius, java.awt.Color color) {
        g.setColor(color);
        g.fill(new Ellipse2D.Double(x - radius, y - radius, 2 * radius, 2 * radius));
    }

    private static byte[] png(BufferedImage image) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    /** Superfície de vidro com borda fina; com destaque quando ativa ou sob o cursor. */
    static void panel(Canvas canvas, int x, int y, int width, int height, int radius, boolean active) {
        int fill = height < 30 ? active ? Shapes.mix(Theme.CONTROL_HOVER, Theme.ACCENT, 0.06F) : Theme.CONTROL
                : active ? Shapes.mix(Theme.SURFACE_HOVER, Theme.ACCENT, 0.06F) : Theme.SURFACE;
        if (active) {
            Shapes.rounded(canvas, x, y, width, height, radius, Theme.ACCENT & 0x00FFFFFF | 0x80000000);
            Shapes.rounded(canvas, x + 1, y + 1, width - 2, height - 2, radius - 1, fill);
        } else {
            Shapes.rounded(canvas, x, y, width, height, radius, fill);
        }
    }

    /** Texto ampliado, com espaço entre as letras, centrado em {@code centerX}. */

    /** O nome do client, pintado no tamanho em que aparece; {@code scale} é pixels por unidade. */
    static void wordmark(Platform platform, Canvas canvas, int centerX, int centerY, int wide, int scale) {
        int pixels = Math.min(1024, wide * scale);
        if (name == null || nameSize != pixels) {
            BufferedImage image = new BufferedImage(pixels, pixels, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = image.createGraphics();
            g.setColor(java.awt.Color.WHITE);
            Wordmark.paint(g, pixels);
            g.dispose();
            try {
                Picture fresh = platform.picture(png(image));
                if (name != null) {
                    name.release();
                }
                name = fresh;
                nameSize = pixels;
            } catch (IOException | RuntimeException e) {
                System.err.println("[Yin Client] Não foi possível desenhar o nome: " + e.getMessage());
                return;
            }
        }
        canvas.picture(name, centerX - wide / 2, centerY - wide / 2, wide, wide);
    }
}
