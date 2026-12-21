package com.yinclient.moderno.ui;

import com.yinclient.staff.common.Role;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

/** Desenha os selos ao lado dos nicks: um selo arredondado com um símbolo branco, em PNG. */
public final class RoleArt {

    /** Cor do selo de quem perdeu o acesso aos cosméticos. */
    public static final int SUSPENDED_COLOR = 0xFFE5484D;

    private RoleArt() {
    }

    public static int color(Role role) {
        switch (role) {
            case DONO:
                return 0xFFF2A93B;
            case DESENVOLVEDOR:
                return 0xFF23B5D3;
            case GERENTE:
                return 0xFFA35CF0;
            case MODERADOR:
                return 0xFF5571F2;
            default:
                return 0xFF3DBE7C;
        }
    }

    public static byte[] role(Role role, int pixels) throws IOException {
        return client(color(role), pixels);
    }

    public static byte[] client(int color, int pixels) throws IOException {
        return mark(color, pixels);
    }

    /** O yin-yang na cor dada, sem placa: no tamanho do Tab a placa deixava o símbolo embolado. */
    private static byte[] mark(int color, int pixels) throws IOException {
        BufferedImage image = new BufferedImage(pixels, pixels, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.scale(pixels / 16.0, pixels / 16.0);
        g.setColor(new Color(color | 0xFF000000));
        g.fill(circle(8, 8, 8));
        g.setColor(Color.WHITE);
        Area light = new Area(circle(8, 8, 8));
        light.intersect(new Area(new Rectangle2D.Double(0, 0, 8, 16)));
        light.add(new Area(circle(8, 4, 4)));
        light.subtract(new Area(circle(8, 12, 4)));
        light.subtract(new Area(circle(8, 4, 1.4)));
        light.add(new Area(circle(8, 12, 1.4)));
        g.fill(light);
        g.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    public static byte[] suspended(int pixels) throws IOException {
        return png(pixels, SUSPENDED_COLOR, g -> {
            g.setStroke(new BasicStroke(2.6F, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(line(4.6, 4.6, 11.4, 11.4));
            g.draw(line(11.4, 4.6, 4.6, 11.4));
        });
    }

    private interface Painter {
        void paint(Graphics2D graphics);
    }

    private static byte[] png(int pixels, int color, Painter symbol) throws IOException {
        BufferedImage image = new BufferedImage(pixels, pixels, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.scale(pixels / 16.0, pixels / 16.0);
        RoundRectangle2D plate = new RoundRectangle2D.Double(0, 0, 16, 16, 8, 8);
        g.setColor(new Color(color | 0xFF000000));
        g.fill(plate);
        int shade = 0xFF000000 | ((color >> 16 & 0xFF) * 4 / 5) << 16 | ((color >> 8 & 0xFF) * 4 / 5) << 8
                | (color & 0xFF) * 4 / 5;
        Area half = new Area(plate);
        half.intersect(new Area(new Rectangle2D.Double(0, 8, 16, 8)));
        g.setColor(new Color(shade));
        g.fill(half);
        g.setColor(Color.WHITE);
        symbol.paint(g);
        g.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    private static Path2D line(double... points) {
        Path2D path = new Path2D.Double();
        path.moveTo(points[0], points[1]);
        for (int i = 2; i < points.length; i += 2) {
            path.lineTo(points[i], points[i + 1]);
        }
        return path;
    }

    private static void polygon(Graphics2D g, double... points) {
        Path2D path = line(points);
        path.closePath();
        g.fill(path);
    }

    private static Ellipse2D circle(double x, double y, double radius) {
        return new Ellipse2D.Double(x - radius, y - radius, radius * 2, radius * 2);
    }

    private static void glyph(Role role, Graphics2D g) {
        switch (role) {
            case DONO:
                polygon(g, 2.8, 4.6, 5.8, 7.2, 8, 3.2, 10.2, 7.2, 13.2, 4.6, 12.4, 10.4, 3.6, 10.4);
                g.fill(new RoundRectangle2D.Double(3.6, 11.4, 8.8, 1.7, 1, 1));
                break;
            case DESENVOLVEDOR:
                g.setStroke(new BasicStroke(1.6F, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(line(5, 5, 2.6, 8, 5, 11));
                g.draw(line(11, 5, 13.4, 8, 11, 11));
                g.draw(line(9.2, 4, 6.8, 12));
                break;
            case GERENTE:
                polygon(g, 8, 2.8, 13, 8, 8, 13.2, 3, 8);
                break;
            case MODERADOR: {
                Path2D shield = new Path2D.Double();
                shield.moveTo(8, 2.6);
                shield.lineTo(13, 4.4);
                shield.curveTo(13, 9.2, 11.2, 11.8, 8, 13.6);
                shield.curveTo(4.8, 11.8, 3, 9.2, 3, 4.4);
                shield.closePath();
                g.fill(shield);
                break;
            }
            default: {
                double[] points = new double[20];
                for (int i = 0; i < 10; i++) {
                    double angle = Math.PI * i / 5 - Math.PI / 2;
                    double radius = i % 2 == 0 ? 6 : 2.7;
                    points[i * 2] = 8 + Math.cos(angle) * radius;
                    points[i * 2 + 1] = 8.4 + Math.sin(angle) * radius;
                }
                polygon(g, points);
                break;
            }
        }
    }
}
