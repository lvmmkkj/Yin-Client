package com.yinclient.render;

import com.yinclient.staff.common.Role;
import net.minecraft.client.renderer.GlStateManager;

import java.awt.BasicStroke;
import java.awt.Graphics2D;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.util.EnumMap;
import java.util.Map;

/** Os ícones que aparecem ao lado de um nick: um selo arredondado com um símbolo branco. */
public final class RoleBadge {

    /** Largura e altura ocupadas, em unidades da tela. */
    public static final int SIZE = 8;

    /** Cor do selo de quem perdeu o acesso aos cosméticos. */
    public static final int SUSPENDED_COLOR = 0xFFE5484D;

    private static final int WHITE = 0xFFFFFFFF;

    static final SmoothIcon PLATE = new SmoothIcon(g -> g.fill(plate()));
    /** A metade de baixo do selo, um pouco mais escura. */
    static final SmoothIcon SHADE = new SmoothIcon(g -> {
        Area half = new Area(plate());
        half.intersect(new Area(new Rectangle2D.Double(0, 8, 16, 8)));
        g.fill(half);
    });
    static final SmoothIcon CLIENT = new SmoothIcon(RoleBadge::client);
    static final SmoothIcon CROSS = new SmoothIcon(g -> {
        g.setStroke(new BasicStroke(2.6F, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(line(4.6, 4.6, 11.4, 11.4));
        g.draw(line(11.4, 4.6, 4.6, 11.4));
    });
    static final Map<Role, SmoothIcon> GLYPHS = new EnumMap<Role, SmoothIcon>(Role.class);

    static {
        for (Role each : Role.values()) {
            final Role role = each;
            GLYPHS.put(role, new SmoothIcon(g -> glyph(role, g)));
        }
    }

    private RoleBadge() {
    }

    /** Cor do selo de um cargo. */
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

    private static RoundRectangle2D plate() {
        return new RoundRectangle2D.Double(0, 0, 16, 16, 8, 8);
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

    /** O símbolo do client em uma cor só: um aro com a metade clara preenchida. */
    private static void client(Graphics2D g) {
        Area ring = new Area(new Ellipse2D.Double(2.2, 2.2, 11.6, 11.6));
        ring.subtract(new Area(new Ellipse2D.Double(3.2, 3.2, 9.6, 9.6)));
        ring.add(YinMark.light(8, 8, 5.4));
        g.fill(ring);
    }

    private static void badge(int x, int y, int color, SmoothIcon symbol) {
        int shade = 0xFF000000 | ((color >> 16 & 0xFF) * 4 / 5) << 16 | ((color >> 8 & 0xFF) * 4 / 5) << 8
                | (color & 0xFF) * 4 / 5;
        PLATE.draw(x, y, SIZE, color | 0xFF000000);
        SHADE.draw(x, y, SIZE, shade);
        symbol.draw(x, y, SIZE, WHITE);
        GlStateManager.disableBlend();
    }

    /** O yin-yang na cor dada, sem placa: a 8 unidades a placa deixava o símbolo embolado. */
    private static void mark(int x, int y, int color) {
        YinMark.DISC.draw(x, y, SIZE, color | 0xFF000000);
        YinMark.LIGHT.draw(x, y, SIZE, WHITE);
        GlStateManager.disableBlend();
    }

    /** O selo de um cargo, em {@link #SIZE} unidades a partir de (x, y). */
    public static void draw(Role role, int x, int y) {
        mark(x, y, color(role));
    }

    /** O selo de quem usa o Yin Client, na cor escolhida pelo usuário. */
    public static void drawClient(int x, int y, int color) {
        mark(x, y, color);
    }

    /** O X de quem perdeu o acesso aos cosméticos por mau uso. */
    public static void drawSuspended(int x, int y) {
        badge(x, y, SUSPENDED_COLOR, CROSS);
    }
}
