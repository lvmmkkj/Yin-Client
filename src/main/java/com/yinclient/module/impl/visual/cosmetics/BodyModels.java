package com.yinclient.module.impl.visual.cosmetics;

import net.minecraft.client.renderer.GlStateManager;

import static com.yinclient.module.impl.visual.cosmetics.HeadModels.*;
import static com.yinclient.module.impl.visual.cosmetics.Primitives.*;

/** Os itens de tronco e costas. */
final class BodyModels {

    private BodyModels() {
    }

    static void katana(int color) {
        double c = Math.cos(0.663);
        double s = Math.sin(0.663);
        for (int i = 0; i < 14; i++) {
            double b = -3.6 + i;
            double n = b + 1;
            double bend = i * i * 0.006;
            double next = (i + 1) * (i + 1) * 0.006;
            double half = i == 13 ? 0 : 0.6;
            double ax = -b * s + bend * c;
            double ay = 6 + b * c + bend * s;
            double bx = -n * s + next * c;
            double by = 6 + n * c + next * s;
            Mesh.quad(0xFFF4F6FB, ax - 0.6 * c, ay - 0.6 * s, 2.9, bx - half * c, by - half * s, 2.9, bx, by, 3.2, ax, ay,
                    3.2);
            Mesh.quad(0xFFAEB6C6, ax, ay, 3.2, bx, by, 3.2, bx + half * c, by + half * s, 2.9, ax + 0.6 * c, ay + 0.6 * s,
                    2.9);
        }
        double gx = 3.9 * s;
        double gy = 6 - 3.9 * c;
        prism(0xFFF5C84C, oval(gx, gy, 1.5, 1.5, 1), 3.4, 2.4);
        for (int i = 0; i < 7; i++) {
            double b = -4.2 - i * 0.82;
            double n = b - 0.82;
            rod(i % 2 == 0 ? color : Mesh.shade(color, 0.45F), 8, -b * s, 6 + b * c, 2.9, -n * s, 6 + n * c, 2.9, 0.62,
                    0.62);
        }
        gem(0xFFF5C84C, 10.2 * s, 6 - 10.2 * c, 2.9, 0.8, 0.8);
    }

    static void shield(int color) {
        double[] outline = new double[]{-4.6, 1.2, -1.5, 0.8, 0, 1.3, 1.5, 0.8, 4.6, 1.2, 4.5, 5.2, 3.2, 8.6, 0, 11.6,
                -3.2, 8.6, -4.5, 5.2};
        int n = outline.length / 2;
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            double ax = outline[i * 2];
            double ay = outline[i * 2 + 1];
            double bx = outline[j * 2];
            double by = outline[j * 2 + 1];
            Mesh.triangle(Mesh.shade(color, (float) (0.9 + 0.2 * Math.cos(i * 0.7 + 1))), 0, 5, 3.7, ax, ay, 2.6, bx, by,
                    2.6);
            rod(0xFFC9CFDC, 6, ax, ay, 2.6, bx, by, 2.6, 0.45, 0.45);
            gem(0xFFF2F3F7, ax, ay, 3, 0.35, 0.35);
        }
        shape(0xFF8A92A6, outline, 2.25);
        for (int side = -1; side <= 1; side += 2) {
            rod(0xFFF2F3F7, 5, 0, 5, 3.9, side * 2.6, 2.8, 3.3, 0.4, 0.15);
            rod(0xFFF2F3F7, 5, 0, 5, 3.9, side * 1.8, 8.4, 3.2, 0.4, 0.15);
        }
        ball(0xFFF5C84C, 0, 5, 3.7, 0.9);
    }

    static void bodyReal(Loadout loadout, float swing, float age) {
        int color = loadout.color(Slot.BODY);
        switch (loadout.item(Slot.BODY)) {
            case 1:
                pad(color, 0, 5.6, 3.5, 4.4, 4.5, 2.1);
                pad(Mesh.shade(color, 0.78F), 0, 7.4, 2.7, 2.2, 5.5, 4.5);
                pad(Mesh.shade(color, 1.12F), 0, 2.9, 3.6, 1.9, 5, 4.4);
                rod(0xFF2B2E3A, 5, -2.2, 6.2, 5.6, 2.2, 6.2, 5.6, 0.14, 0.14);
                gem(0xFFD9DCE4, 0, 4.5, 5.2, 0.6, 0.6);
                rod(Mesh.shade(color, 0.55F), 6, -1.2, 1.2, 4.4, 1.2, 1.2, 4.4, 0.35, 0.35);
                for (int side = -1; side <= 1; side += 2) {
                    pad(Mesh.shade(color, 0.9F), side * 3.5, 7.2, 0.8, 1.9, 4, 2.4);
                    rod(Mesh.shade(color, 0.55F), 6, side * 2.8, 1.6, 2.6, side * 2.8, -0.4, 1.6, 0.45, 0.45);
                    rod(Mesh.shade(color, 0.55F), 6, side * 2.8, -0.4, 1.6, side * 2.8, -0.4, -1.8, 0.45, 0.45);
                    rod(Mesh.shade(color, 0.55F), 6, side * 2.8, -0.4, -1.8, side * 2.9, 3, -2.4, 0.45, 0.4);
                    rod(Mesh.shade(color, 0.55F), 6, side * 2.9, 3, -2.4, side * 3.4, 8, -2.2, 0.4, 0.35);
                }
                break;
            case 2:
                katana(color);
                break;
            case 3:
                shield(color);
                break;
            case 4: {
                double sway = Math.sin(age * 0.09F) * 0.5 + swing * 2;
                for (int i = 0; i < 16; i++) {
                    double a = Math.PI * 2 * i / 16;
                    double b = Math.PI * 2 * (i + 1) / 16;
                    rod(Mesh.shade(color, i % 2 == 0 ? 1.0F : 0.88F), 8, Math.cos(a) * 4.1, 0.5 + Math.sin(a) * 0.35,
                            Math.sin(a) * 2.4, Math.cos(b) * 4.1, 0.5 + Math.sin(b) * 0.35, Math.sin(b) * 2.4, 1.15,
                            1.15);
                }
                for (int i = 0; i < 8; i++) {
                    double x = 0.8 + sway * i * 0.08;
                    double nx = 0.8 + sway * (i + 1) * 0.08;
                    double y = 1 + i * 1.05;
                    double z = -3.3 - Math.sin(i * 0.8 + age * 0.1) * 0.25;
                    double nz = -3.3 - Math.sin((i + 1) * 0.8 + age * 0.1) * 0.25;
                    int stripe = Mesh.shade(color, i == 5 || i == 6 ? 0.6F : 0.96F);
                    Mesh.quad(Mesh.shade(stripe, 1.08F), x, y, z, x + 1.3, y, z - 0.35, nx + 1.3, y + 1.05, nz - 0.35, nx,
                            y + 1.05, nz);
                    Mesh.quad(Mesh.shade(stripe, 0.86F), x + 1.3, y, z - 0.35, x + 2.6, y, z, nx + 2.6, y + 1.05, nz,
                            nx + 1.3, y + 1.05, nz - 0.35);
                }
                for (int i = 0; i < 5; i++) {
                    double x = 1 + sway * 0.64 + i * 0.55;
                    rod(Mesh.shade(color, 0.75F), 4, x, 9.4, -3.3, x + sway * 0.1, 10.8, -3.3, 0.18, 0.1);
                }
                break;
            }
            case 5:
                for (int side = -1; side <= 1; side += 2) {
                    Mesh.triangle(0xFFF2F3F7, side * 0.3, 0.2, -2.35, side * 2.9, 0, -2.2, side * 1.3, 2.4, -2.3);
                }
                prism(Mesh.shade(color, 1.1F), new double[]{-1.1, 0.4, 1.1, 0.4, 0.7, 2, -0.7, 2}, -2.8, -2.3);
                for (int i = 0; i < 6; i++) {
                    double y = 2 + i * 1.1;
                    double low = y + 1.1;
                    double half = 0.65 + i * 0.13;
                    double wide = half + 0.13;
                    float light = (float) (1.02 - i * 0.025);
                    Mesh.quad(Mesh.shade(color, light * 1.08F), -half, y, -2.35, 0, y, -2.75, 0, low, -2.75, -wide, low,
                            -2.35);
                    Mesh.quad(Mesh.shade(color, light * 0.8F), 0, y, -2.75, half, y, -2.35, wide, low, -2.35, 0, low, -2.75);
                }
                Mesh.triangle(Mesh.shade(color, 0.95F), -1.43, 8.6, -2.35, 0, 8.6, -2.75, 0, 10.4, -2.4);
                Mesh.triangle(Mesh.shade(color, 0.72F), 0, 8.6, -2.75, 1.43, 8.6, -2.35, 0, 10.4, -2.4);
                rod(0xFFF5C84C, 4, -0.9, 4.2, -2.75, 0.9, 4.2, -2.75, 0.16, 0.16);
                break;
            case 6:
                for (int i = 0; i < 14; i++) {
                    double t = i / 14.0;
                    double u = (i + 1) / 14.0;
                    double ax = Math.sin(age * 0.1 - t * 5) * t * 3;
                    double bx = Math.sin(age * 0.1 - u * 5) * u * 3;
                    int tone = i >= 11 ? Mesh.blend(color, 0xFFFFFFFF, 0.6F) : Mesh.shade(color, i % 2 == 0 ? 1.0F : 0.94F);
                    rod(tone, 8, ax, bez(10.4, 16, 7, t), bez(2, 8, 11, t), bx, bez(10.4, 16, 7, u), bez(2, 8, 11, u),
                            0.7 + 0.75 * Math.sin(Math.PI * (0.1 + t * 0.8)), 0.7 + 0.75 * Math.sin(Math.PI * (0.1 + u * 0.8)));
                }
                gem(Mesh.blend(color, 0xFFFFFFFF, 0.6F), Math.sin(age * 0.1 - 5) * 3, 7, 11, 0.8, 1.6);
                break;
            default:
                break;
        }
    }

    /** Itens do tronco: a frente fica em z = -2 e as costas em z = +2. */
    static void body(Loadout loadout, float swing, float age) {
        if (Extras.body(loadout.item(Slot.BODY), loadout.color(Slot.BODY), age)) {
            return;
        }
        if (!loadout.pixel(Slot.BODY)) {
            bodyReal(loadout, swing, age);
            return;
        }
        int color = loadout.color(Slot.BODY);
        switch (loadout.item(Slot.BODY)) {
            case 1:
                Mesh.box(color, -3.4, 1.4, 2.2, 6.8, 8.4, 2.8);
                Mesh.box(Mesh.shade(color, 0.7F), -2.6, 5.4, 5.05, 5.2, 3.6, 1);
                Mesh.box(Mesh.shade(color, 0.85F), -3.5, 1.3, 2.1, 7, 1.8, 3);
                Mesh.box(0xFFD9DCE4, -0.5, 5.7, 6.1, 1, 0.7, 0.2);
                for (int side = -1; side <= 1; side += 2) {
                    Mesh.box(Mesh.shade(color, 0.55F), side * 2.8 - 0.5, 0, -2.4, 1, 8, 0.35);
                    Mesh.box(Mesh.shade(color, 0.55F), side * 2.8 - 0.5, -0.4, -2.2, 1, 0.5, 4.6);
                }
                break;
            case 2:
                GlStateManager.pushMatrix();
                GlStateManager.translate(0, 6 * 0.0625F, 2.9F * 0.0625F);
                GlStateManager.rotate(38, 0, 0, 1);
                Mesh.box(0xFFD9DEE8, -0.5, -4, -0.2, 1, 13, 0.4);
                Mesh.triangle(0xFFD9DEE8, -0.5, 9, 0, 0.5, 9, 0, 0.5, 10.6, 0);
                Mesh.box(0xFFF5C84C, -1.6, -4.8, -0.5, 3.2, 0.8, 1);
                for (int i = 0; i < 5; i++) {
                    Mesh.box(i % 2 == 0 ? color : Mesh.shade(color, 0.45F), -0.6, -9.8 + i, -0.45, 1.2, 1, 0.9);
                }
                GlStateManager.popMatrix();
                break;
            case 3:
                fanShield(Mesh.shade(0xFFB9BFCC, 0.9F), 4.6, 2.45);
                fanShield(color, 3.8, 2.6);
                Mesh.box(0xFFF2F3F7, -0.5, 3.2, 2.7, 1, 4.6, 0.15);
                Mesh.box(0xFFF2F3F7, -2.2, 4.6, 2.7, 4.4, 1, 0.15);
                break;
            case 4: {
                float sway = (float) Math.sin(age * 0.09F) * 0.5F + swing * 2;
                Mesh.box(color, -4.5, -0.6, -3, 9, 2.2, 1.1);
                Mesh.box(color, -4.5, -0.6, 1.9, 9, 2.2, 1.1);
                for (int side = -1; side <= 1; side += 2) {
                    Mesh.box(color, side * 4.5 - 0.5, -0.6, -2, 1, 2, 4);
                }
                for (int i = 0; i < 5; i++) {
                    int stripe = i % 2 == 0 ? Mesh.shade(color, 0.9F) : Mesh.shade(color, 0.6F);
                    Mesh.box(stripe, 1.2 + sway * i * 0.12, 1.6 + i * 1.5, -3.1 - i * 0.05, 2.4, 1.55, 0.6);
                }
                break;
            }
            case 5:
                Mesh.box(0xFFF2F3F7, -2.4, 0, -2.2, 4.8, 1, 0.15);
                Mesh.box(color, -0.8, 0.5, -2.45, 1.6, 1.3, 0.35);
                Mesh.quad(Mesh.shade(color, 0.9F), -0.55, 1.8, -2.4, 0.55, 1.8, -2.4, 1.3, 7.6, -2.4, -1.3, 7.6, -2.4);
                Mesh.triangle(Mesh.shade(color, 0.9F), -1.3, 7.6, -2.4, 1.3, 7.6, -2.4, 0, 9.4, -2.4);
                break;
            case 6:
                for (int i = 0; i < 9; i++) {
                    double sway = Math.sin(age * 0.1 - i * 0.55) * i * 0.35;
                    double thick = 1.9 - i * 0.1;
                    Mesh.box(i >= 7 ? Mesh.shade(color, 1.35F) : color, sway - thick / 2,
                            10.4 + i * 0.35 - Math.max(0, i - 5) * 1.1, 2 + i * 1.15, thick, thick, 1.3);
                }
                break;
            default:
                break;
        }
    }

    static void fanShield(int color, double half, double z) {
        Mesh.quad(color, -half, 1.4, z, half, 1.4, z, half, 6.4, z, -half, 6.4, z);
        Mesh.triangle(color, -half, 6.4, z, half, 6.4, z, 0, 6.4 + half * 1.1, z);
    }
}
