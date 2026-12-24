package com.yinclient.moderno.ui;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.moderno.core.Picture;
import com.yinclient.moderno.core.Platform;
import com.yinclient.render.Theme;

import java.util.LinkedHashMap;
import java.util.Map;

/** Formas feitas só de retângulos, para valerem em todas as versões do jogo. */
public final class Shapes {

    private Shapes() {
    }

    /**
     * Cantos, círculos e anéis já pintados, por tamanho e cor. Desenhá-los com um retângulo por pixel criava
     * milhares de elementos por quadro, e nas versões novas o jogo compara cada elemento com os outros: os
     * menus travavam. Assim cada forma vira poucas imagens.
     */
    private static volatile Platform platform;
    private static boolean picturesFailed;
    private static final int CACHE = 384;
    private static final Map<Long, Picture[]> PICTURES = new LinkedHashMap<Long, Picture[]>(64, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, Picture[]> eldest) {
            if (size() > CACHE) {
                for (Picture picture : eldest.getValue()) {
                    picture.release();
                }
                return true;
            }
            return false;
        }
    };

    /** Liga as formas prontas; sem isso (ou se falhar) tudo continua feito de retângulos. */
    public static void use(Platform game) {
        platform = game;
    }

    private static Picture[] cached(long key, java.util.function.Supplier<int[][]> paint, int width, int height) {
        Platform game = platform;
        if (game == null || picturesFailed) {
            return null;
        }
        Picture[] pictures = PICTURES.get(key);
        if (pictures != null) {
            return pictures;
        }
        try {
            int[][] images = paint.get();
            pictures = new Picture[images.length];
            for (int i = 0; i < images.length; i++) {
                pictures[i] = game.picture(SoftFigure.encode(images[i], width, height));
            }
            PICTURES.put(key, pictures);
            return pictures;
        } catch (java.io.IOException | RuntimeException e) {
            picturesFailed = true;
            System.err.println("[Yin Client] Formas sem imagens prontas: " + e.getMessage());
            return null;
        }
    }

    public static int alpha(int argb, float factor) {
        int alpha = Math.max(0, Math.min(255, Math.round((argb >>> 24) * factor)));
        return alpha << 24 | argb & 0x00FFFFFF;
    }

    public static int mix(int from, int to, float amount) {
        float t = Math.max(0, Math.min(1, amount));
        int result = 0;
        for (int shift = 24; shift >= 0; shift -= 8) {
            int a = from >>> shift & 0xFF;
            int b = to >>> shift & 0xFF;
            result |= Math.round(a + (b - a) * t) << shift;
        }
        return result;
    }

    /** Amostras por pixel na borda; mais que isso não muda o resultado visível. */
    private static final int SAMPLES = 4;

    /** Pixels de imagem por unidade: as formas são pintadas maiores que o desenho, para a borda não serrilhar. */
    private static int detail(int size) {
        return size > 64 ? 2 : 4;
    }

    /** Retângulo de cantos arredondados, com a borda suavizada por transparência parcial. */
    public static void rounded(Canvas canvas, int x, int y, int width, int height, int radius, int argb) {
        // Cartões e botões ganham contorno e relevo; barras finas e chaves redondas ficam como são.
        int edge = width >= 10 && height >= 10 && radius * 2 < height ? Theme.edge(argb) : 0;
        if (edge == 0) {
            plain(canvas, x, y, width, height, radius, argb);
            return;
        }
        plain(canvas, x, y, width, height, radius, edge);
        plain(canvas, x + 1, y + 1, width - 2, height - 2, radius - 1, argb);
        if (Theme.raised(argb)) {
            canvas.fill(x + radius, y + 1, width - 2 * radius, 1, Theme.SHINE);
        }
    }

    private static void plain(Canvas canvas, int x, int y, int width, int height, int radius, int argb) {
        int r = Math.max(0, Math.min(radius, Math.min(width, height) / 2));
        if (r == 0) {
            canvas.fill(x, y, width, height, argb);
            return;
        }
        int fine = r * detail(r);
        Picture[] corners = r < 2 ? null : cached(1L << 56 | (long) r << 32 | (argb & 0xFFFFFFFFL),
                () -> corners(fine, argb), fine, fine);
        if (corners != null) {
            canvas.picture(corners[0], x, y, r, r);
            canvas.picture(corners[1], x + width - r, y, r, r);
            canvas.picture(corners[2], x, y + height - r, r, r);
            canvas.picture(corners[3], x + width - r, y + height - r, r, r);
            if (width > 2 * r) {
                canvas.fill(x + r, y, width - 2 * r, r, argb);
                canvas.fill(x + r, y + height - r, width - 2 * r, r, argb);
            }
            canvas.fill(x, y + r, width, height - 2 * r, argb);
            return;
        }
        float[] cover = new float[r];
        for (int i = 0; i < r; i++) {
            // Cobertura de cada pixel do canto, na linha i, medida em subamostras.
            for (int c = 0; c < r; c++) {
                float sum = 0;
                for (int s = 0; s < SAMPLES; s++) {
                    double yy = i + (s + 0.5) / SAMPLES;
                    double dy = r - yy;
                    double inset = r - Math.sqrt(Math.max(0, r * (double) r - dy * dy));
                    sum += (float) Math.max(0, Math.min(1, c + 1 - inset));
                }
                cover[c] = sum / SAMPLES;
            }
            int solid = r;
            for (int c = 0; c < r; c++) {
                if (cover[c] >= 0.999F) {
                    solid = c;
                    break;
                }
            }
            canvas.fill(x + solid, y + i, width - 2 * solid, 1, argb);
            canvas.fill(x + solid, y + height - 1 - i, width - 2 * solid, 1, argb);
            for (int c = 0; c < solid; c++) {
                if (cover[c] > 0.001F) {
                    int edge = alpha(argb, cover[c]);
                    canvas.fill(x + c, y + i, 1, 1, edge);
                    canvas.fill(x + width - 1 - c, y + i, 1, 1, edge);
                    canvas.fill(x + c, y + height - 1 - i, 1, 1, edge);
                    canvas.fill(x + width - 1 - c, y + height - 1 - i, 1, 1, edge);
                }
            }
        }
        canvas.fill(x, y + r, width, height - 2 * r, argb);
    }

    /** Círculo com a borda suavizada por transparência parcial. */
    public static void circle(Canvas canvas, float cx, float cy, float radius, int argb) {
        int r = Math.max(1, Math.round(radius));
        int x = Math.round(cx);
        int y = Math.round(cy);
        int fine = r * detail(r);
        Picture[] disc = r < 2 ? null : cached(2L << 56 | (long) r << 32 | (argb & 0xFFFFFFFFL),
                () -> new int[][]{circleImage(fine, argb)}, 2 * fine, 2 * fine);
        if (disc != null) {
            canvas.picture(disc[0], x - r, y - r, 2 * r, 2 * r);
            return;
        }
        float[] cover = new float[r];
        for (int j = -r; j < r; j++) {
            for (int c = 0; c < r; c++) {
                float sum = 0;
                for (int s = 0; s < SAMPLES; s++) {
                    double yy = j + (s + 0.5) / SAMPLES;
                    double half = Math.sqrt(Math.max(0, r * (double) r - yy * yy));
                    sum += (float) Math.max(0, Math.min(c + 1, half) - c);
                }
                cover[c] = sum / SAMPLES;
            }
            int inner = 0;
            while (inner < r && cover[inner] >= 0.999F) {
                inner++;
            }
            if (inner > 0) {
                canvas.fill(x - inner, y + j, 2 * inner, 1, argb);
            }
            for (int c = inner; c < r; c++) {
                if (cover[c] > 0.001F) {
                    int edge = alpha(argb, cover[c]);
                    canvas.fill(x + c, y + j, 1, 1, edge);
                    canvas.fill(x - 1 - c, y + j, 1, 1, edge);
                }
            }
        }
    }

    /** Disco sem suavizar: um retângulo por linha, barato o bastante para brilhos que se repetem a cada quadro. */
    public static void disc(Canvas canvas, float cx, float cy, float radius, int argb) {
        int r = Math.max(1, Math.round(radius));
        int x = Math.round(cx);
        int y = Math.round(cy);
        for (int dy = -r; dy <= r; dy++) {
            int half = (int) Math.round(Math.sqrt(Math.max(0, r * (double) r - dy * (double) dy)));
            if (half > 0) {
                canvas.fill(x - half, y + dy, 2 * half, 1, argb);
            }
        }
    }

    /** Reta de 1 de espessura. */
    public static void line(Canvas canvas, float x0, float y0, float x1, float y1, int argb) {
        float dx = x1 - x0;
        float dy = y1 - y0;
        int length = (int) Math.ceil(Math.sqrt(dx * dx + dy * dy));
        if (length <= 0) {
            return;
        }
        canvas.push(x0, y0, 1);
        canvas.turn((float) Math.toDegrees(Math.atan2(dy, dx)));
        canvas.fill(0, 0, length, 1, argb);
        canvas.pop();
    }

    /** Parte de um anel; os ângulos são em graus, no sentido horário a partir da direita. */
    public static void arc(Canvas canvas, float cx, float cy, float inner, float outer, float from, float to,
                           int argb) {
        float middle = (inner + outer) / 2;
        int thick = Math.max(1, Math.round(outer - inner));
        // Passo curto o bastante para os retângulos não deixarem frestas.
        float step = Math.max(1.0F, (float) Math.toDegrees(1.0 / Math.max(1, outer)));
        int wide = Math.max(1, (int) Math.ceil(Math.toRadians(step) * outer) + 1);
        for (float angle = from; angle < to; angle += step) {
            canvas.push(cx, cy, 1);
            canvas.turn(angle);
            canvas.fill(Math.round(middle - thick / 2.0F), -wide / 2, thick, wide, argb);
            canvas.pop();
        }
    }

    public static void ring(Canvas canvas, float cx, float cy, float radius, float thickness, int argb) {
        int quarterRadius = Math.round(radius * 4);
        int quarterThick = Math.round(thickness * 4);
        int half = (int) Math.ceil(radius + thickness / 2) + 1;
        int detail = detail(half);
        int fine = half * detail;
        Picture[] ring = quarterRadius > 0 && quarterRadius < 4096 && quarterThick < 256
                ? cached(3L << 56 | (long) quarterRadius << 44 | (long) quarterThick << 36
                        | (argb & 0xFFFFFFFFL), () -> new int[][]{ringImage(fine, radius * detail,
                        thickness * detail, argb)}, 2 * fine, 2 * fine) : null;
        if (ring != null) {
            int x = Math.round(cx);
            int y = Math.round(cy);
            canvas.picture(ring[0], x - half, y - half, 2 * half, 2 * half);
            return;
        }
        arc(canvas, cx, cy, radius - thickness / 2, radius + thickness / 2, 0, 360, argb);
    }

    /** Brilho que some do centro para as bordas. */
    public static void glow(Canvas canvas, float cx, float cy, float radius, int argb) {
        int steps = 10;
        for (int i = 0; i < steps; i++) {
            float size = radius * (steps - i) / steps;
            disc(canvas, cx, cy, size, alpha(argb, 1.0F / steps));
        }
    }

    /** Os quatro cantos (cima-esquerda, cima-direita, baixo-esquerda, baixo-direita), com a mesma borda de antes. */
    private static int[][] corners(int r, int argb) {
        int[][] out = new int[4][r * r];
        for (int i = 0; i < r; i++) {
            for (int c = 0; c < r; c++) {
                float sum = 0;
                for (int s = 0; s < SAMPLES; s++) {
                    double yy = i + (s + 0.5) / SAMPLES;
                    double dy = r - yy;
                    double inset = r - Math.sqrt(Math.max(0, r * (double) r - dy * dy));
                    sum += (float) Math.max(0, Math.min(1, c + 1 - inset));
                }
                int color = alpha(argb, sum / SAMPLES);
                out[0][i * r + c] = color;
                out[1][i * r + (r - 1 - c)] = color;
                out[2][(r - 1 - i) * r + c] = color;
                out[3][(r - 1 - i) * r + (r - 1 - c)] = color;
            }
        }
        return out;
    }

    private static int[] circleImage(int r, int argb) {
        int side = 2 * r;
        int[] out = new int[side * side];
        for (int j = -r; j < r; j++) {
            for (int c = 0; c < r; c++) {
                float sum = 0;
                for (int s = 0; s < SAMPLES; s++) {
                    double yy = j + (s + 0.5) / SAMPLES;
                    double half = Math.sqrt(Math.max(0, r * (double) r - yy * yy));
                    sum += (float) Math.max(0, Math.min(c + 1, half) - c);
                }
                int color = alpha(argb, sum / SAMPLES);
                out[(j + r) * side + r + c] = color;
                out[(j + r) * side + r - 1 - c] = color;
            }
        }
        return out;
    }

    private static int[] ringImage(int half, float radius, float thickness, int argb) {
        int side = 2 * half;
        int[] out = new int[side * side];
        float inner = radius - thickness / 2;
        float outer = radius + thickness / 2;
        for (int py = 0; py < side; py++) {
            for (int px = 0; px < side; px++) {
                int hits = 0;
                for (int sy = 0; sy < SAMPLES; sy++) {
                    for (int sx = 0; sx < SAMPLES; sx++) {
                        double dx = px + (sx + 0.5) / SAMPLES - half;
                        double dy = py + (sy + 0.5) / SAMPLES - half;
                        double d = Math.sqrt(dx * dx + dy * dy);
                        if (d >= inner && d <= outer) {
                            hits++;
                        }
                    }
                }
                if (hits > 0) {
                    out[py * side + px] = alpha(argb, hits / (float) (SAMPLES * SAMPLES));
                }
            }
        }
        return out;
    }
}
