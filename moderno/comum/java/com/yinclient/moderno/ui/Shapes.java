package com.yinclient.moderno.ui;

import com.yinclient.moderno.core.Canvas;

/** Formas feitas só de retângulos, para valerem em todas as versões do jogo. */
public final class Shapes {

    private Shapes() {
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

    /** Retângulo de cantos arredondados. */
    public static void rounded(Canvas canvas, int x, int y, int width, int height, int radius, int argb) {
        int r = Math.max(0, Math.min(radius, Math.min(width, height) / 2));
        if (r == 0) {
            canvas.fill(x, y, width, height, argb);
            return;
        }
        for (int i = 0; i < r; i++) {
            double dy = r - i - 0.5;
            int inset = r - (int) Math.round(Math.sqrt(r * (double) r - dy * dy));
            canvas.fill(x + inset, y + i, width - 2 * inset, 1, argb);
            canvas.fill(x + inset, y + height - 1 - i, width - 2 * inset, 1, argb);
        }
        canvas.fill(x, y + r, width, height - 2 * r, argb);
    }

    public static void circle(Canvas canvas, float cx, float cy, float radius, int argb) {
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
        arc(canvas, cx, cy, radius - thickness / 2, radius + thickness / 2, 0, 360, argb);
    }

    /** Brilho que some do centro para as bordas. */
    public static void glow(Canvas canvas, float cx, float cy, float radius, int argb) {
        int steps = 10;
        for (int i = 0; i < steps; i++) {
            float size = radius * (steps - i) / steps;
            circle(canvas, cx, cy, size, alpha(argb, 1.0F / steps));
        }
    }
}
