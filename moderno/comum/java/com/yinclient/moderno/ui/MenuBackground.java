package com.yinclient.moderno.ui;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.moderno.core.Picture;
import com.yinclient.moderno.core.Platform;
import com.yinclient.render.Theme;
import com.yinclient.ui.menu.ParticleField;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/** Fundo animado do client fora de um mundo, e a marca. */
public final class MenuBackground {

    private static final float REACH = 52;
    private static final int NIGHT = 0xFF080A10;
    private static final int VIOLET = 0xFF9B6CFF;

    /** Lado das imagens de brilho e de disco; esticadas, continuam lisas por serem degradês. */
    private static final int ART = 128;
    /** Brilhos e discos já pintados, por cor e tipo; desenhar cada um com retângulos travava o menu. */
    private static final Map<Long, Picture> ART_CACHE = new HashMap<>();
    private static boolean artFailed;

    private MenuBackground() {
    }

    public static void draw(Platform platform, Canvas canvas, int width, int height, int mouseX, int mouseY) {
        long now = System.currentTimeMillis();
        canvas.gradient(0, 0, width, height, NIGHT, Shapes.mix(NIGHT, Theme.ACCENT, 0.20F));
        double time = now % 3600000L / 1000.0;
        float size = Math.max(width, height);
        glow(platform, canvas, width * (0.72F + 0.10F * (float) Math.sin(time * 0.11)),
                height * (0.28F + 0.12F * (float) Math.cos(time * 0.09)), size * 0.42F, 0x30000000 | Theme.ACCENT & 0xFFFFFF);
        glow(platform, canvas, width * (0.22F + 0.12F * (float) Math.cos(time * 0.07)),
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
    public static void emblem(Platform platform, Canvas canvas, Picture logo, EmblemArt art, float x, float y,
                              float radius) {
        long now = System.currentTimeMillis();
        float breath = (float) (1 + Math.sin(now / 1600.0)) / 2;
        // A respiração em poucos degraus, para reaproveitar as mesmas imagens.
        int glowAlpha = 36 + Math.round(breath * 8) * 22 / 8;
        glow(platform, canvas, x, y, radius * 2.1F, glowAlpha << 24 | Theme.ACCENT & 0x00FFFFFF);
        float turn = now % 40000L / 40000.0F * 360;
        int half = art.size / 2;
        canvas.picture(art.rings, Math.round(x) - half, Math.round(y) - half, art.size, art.size);
        canvas.push(x, y, 1);
        canvas.turn(turn * 3 % 360);
        canvas.picture(art.arc, -half, -half, art.size, art.size);
        canvas.pop();
        orbit(canvas, x, y, radius * 1.62F, -turn * 2, 2.2F);
        orbit(canvas, x, y, radius * 1.62F, -turn * 2 + 150, 1.4F);
        solid(platform, canvas, x, y, radius + 3, 0xB00B0E17);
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

    /** Brilho que some do centro para as bordas, numa imagem só. */
    static void glow(Platform platform, Canvas canvas, float cx, float cy, float radius, int argb) {
        draw(platform, canvas, cx, cy, radius, argb, true);
    }

    /** Disco cheio com a borda suave, numa imagem só. */
    static void solid(Platform platform, Canvas canvas, float cx, float cy, float radius, int argb) {
        draw(platform, canvas, cx, cy, radius, argb, false);
    }

    private static void draw(Platform platform, Canvas canvas, float cx, float cy, float radius, int argb,
                             boolean glow) {
        Picture picture = art(platform, argb, glow);
        if (picture == null) {
            if (glow) {
                Shapes.glow(canvas, cx, cy, radius, argb);
            } else {
                Shapes.circle(canvas, cx, cy, radius, argb);
            }
            return;
        }
        int r = Math.max(1, Math.round(radius));
        canvas.picture(picture, Math.round(cx) - r, Math.round(cy) - r, 2 * r, 2 * r);
    }

    private static Picture art(Platform platform, int argb, boolean glow) {
        if (artFailed || platform == null) {
            return null;
        }
        long key = (argb & 0xFFFFFFFFL) | (glow ? 1L << 32 : 0);
        Picture cached = ART_CACHE.get(key);
        if (cached != null) {
            return cached;
        }
        // Troca de cor de destaque cria imagens novas; as antigas saem para não acumular.
        if (ART_CACHE.size() >= 32) {
            for (Picture old : ART_CACHE.values()) {
                old.release();
            }
            ART_CACHE.clear();
        }
        try {
            Picture fresh = platform.picture(paint(argb, glow));
            ART_CACHE.put(key, fresh);
            return fresh;
        } catch (IOException | RuntimeException e) {
            artFailed = true;
            System.err.println("[Yin Client] Fundo do menu sem imagens prontas: " + e.getMessage());
            return null;
        }
    }

    private static byte[] paint(int argb, boolean glow) throws IOException {
        BufferedImage image = new BufferedImage(ART, ART, BufferedImage.TYPE_INT_ARGB);
        float alpha = (argb >>> 24) / 255.0F;
        int rgb = argb & 0x00FFFFFF;
        float half = ART / 2.0F;
        for (int y = 0; y < ART; y++) {
            for (int x = 0; x < ART; x++) {
                float dx = x + 0.5F - half;
                float dy = y + 0.5F - half;
                float distance = (float) Math.sqrt(dx * dx + dy * dy) / half;
                float a;
                if (glow) {
                    // O mesmo que dez discos sobrepostos, cada um com um décimo da cor, mas contínuo.
                    float layers = Math.max(0, 10 * (1 - distance));
                    a = 1 - (float) Math.pow(1 - alpha / 10, layers);
                } else {
                    a = alpha * Math.max(0, Math.min(1, (1 - distance) * half));
                }
                image.setRGB(x, y, Math.round(a * 255) << 24 | rgb);
            }
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }
}
