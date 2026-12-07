package com.yinclient.moderno.ui;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.moderno.core.Picture;
import com.yinclient.render.Theme;
import com.yinclient.ui.menu.ParticleField;

/** Fundo animado do client fora de um mundo, e a marca. */
public final class MenuBackground {

    private static final float REACH = 52;
    private static final int NIGHT = 0xFF080A10;
    private static final int VIOLET = 0xFF9B6CFF;

    private MenuBackground() {
    }

    public static void draw(Canvas canvas, int width, int height, int mouseX, int mouseY) {
        long now = System.currentTimeMillis();
        canvas.gradient(0, 0, width, height, NIGHT, Shapes.mix(NIGHT, Theme.ACCENT, 0.20F));
        double time = now % 3600000L / 1000.0;
        float size = Math.max(width, height);
        Shapes.glow(canvas, width * (0.72F + 0.10F * (float) Math.sin(time * 0.11)),
                height * (0.28F + 0.12F * (float) Math.cos(time * 0.09)), size * 0.42F, 0x30000000 | Theme.ACCENT & 0xFFFFFF);
        Shapes.glow(canvas, width * (0.22F + 0.12F * (float) Math.cos(time * 0.07)),
                height * (0.85F + 0.08F * (float) Math.sin(time * 0.13)), size * 0.38F, 0x28000000 | VIOLET & 0xFFFFFF);
        network(canvas, width, height, mouseX, mouseY, now);
        // Escurece a base, onde ficam os textos pequenos.
        canvas.gradient(0, height * 2 / 3, width, height - height * 2 / 3, 0, 0x90000000);
    }

    /** Pontos à deriva, ligados quando próximos entre si ou do cursor. */
    private static void network(Canvas canvas, int width, int height, int mouseX, int mouseY, long now) {
        int count = Math.min(60, ParticleField.count(width, height));
        float[][] points = new float[count][];
        for (int i = 0; i < count; i++) {
            points[i] = ParticleField.position(i, now, width, height);
        }
        int accent = Theme.ACCENT & 0x00FFFFFF;
        for (int i = 0; i < count; i++) {
            for (int j = i + 1; j < count; j++) {
                float near = ParticleField.link(points[i][0] - points[j][0], points[i][1] - points[j][1], REACH);
                if (near > 0) {
                    Shapes.line(canvas, points[i][0], points[i][1], points[j][0], points[j][1],
                            (int) (70 * near) << 24 | accent);
                }
            }
            float near = ParticleField.link(points[i][0] - mouseX, points[i][1] - mouseY, REACH * 1.6F);
            if (near > 0) {
                Shapes.line(canvas, points[i][0], points[i][1], mouseX, mouseY, (int) (130 * near) << 24 | accent);
            }
        }
        for (int i = 0; i < count; i++) {
            int alpha = 60 + (int) (60 * (1 + Math.sin(now / 900.0 + i)) / 2);
            Shapes.circle(canvas, points[i][0], points[i][1], 0.6F + i % 3 * 0.35F, alpha << 24 | 0x00DCE2FF);
        }
    }

    /** A marca grande, girando devagar entre anéis, para o lado livre da tela inicial. */
    public static void emblem(Canvas canvas, Picture logo, EmblemArt art, float x, float y, float radius) {
        long now = System.currentTimeMillis();
        float breath = (float) (1 + Math.sin(now / 1600.0)) / 2;
        Shapes.glow(canvas, x, y, radius * 2.1F, (int) (36 + 22 * breath) << 24 | Theme.ACCENT & 0x00FFFFFF);
        float turn = now % 40000L / 40000.0F * 360;
        int half = art.size / 2;
        canvas.picture(art.rings, Math.round(x) - half, Math.round(y) - half, art.size, art.size);
        canvas.push(x, y, 1);
        canvas.turn(turn * 3 % 360);
        canvas.picture(art.arc, -half, -half, art.size, art.size);
        canvas.pop();
        orbit(canvas, x, y, radius * 1.62F, -turn * 2, 2.2F);
        orbit(canvas, x, y, radius * 1.62F, -turn * 2 + 150, 1.4F);
        Shapes.circle(canvas, x, y, radius + 3, 0xB00B0E17);
        canvas.push(x, y, 1);
        canvas.turn(turn);
        logo(canvas, logo, art, 0, 0, radius);
        canvas.pop();
    }

    private static void orbit(Canvas canvas, float x, float y, float radius, float degrees, float size) {
        double angle = Math.toRadians(degrees);
        Shapes.circle(canvas, x + (float) Math.cos(angle) * radius, y + (float) Math.sin(angle) * radius, size,
                0xC0DCE2FF);
    }

    /** Marca do client: a gota "yin" na cor de destaque, com a outra metade só em contorno. */
    public static void logo(Canvas canvas, Picture logo, EmblemArt art, float x, float y, float radius) {
        int offset = art.size / 2;
        canvas.picture(art.rim, Math.round(x) - offset, Math.round(y) - offset, art.size, art.size);
        if (logo != null) {
            // logo.png tem a gota branca com raio 120 numa grade de 256
            float half = radius * 128 / 120;
            canvas.picture(logo, Math.round(x - half), Math.round(y - half), Math.round(half * 2), Math.round(half * 2));
        }
    }
}
