package com.yinclient.module.impl.visual.cosmetics;

import static com.yinclient.module.impl.visual.cosmetics.Primitives.*;

/** As auras em volta do personagem. */
final class AuraModels {

    private AuraModels() {
    }

    /** Coração arredondado com espessura. */
    static void heart(int color, double x, double y, double z, double size) {
        double[] p = new double[28];
        for (int i = 0; i < 14; i++) {
            double a = Math.PI * 2 * i / 14;
            double s = Math.sin(a);
            p[i * 2] = x + s * s * s * size;
            p[i * 2 + 1] = y - (13 * Math.cos(a) - 5 * Math.cos(2 * a) - 2 * Math.cos(3 * a) - Math.cos(4 * a))
                    * size / 16;
        }
        prism(color, p, z - 0.35, z + 0.35);
    }

    /** Estrela de cinco pontas com espessura. */
    static void star(int color, double x, double y, double z, double size) {
        for (int i = 0; i < 5; i++) {
            double a = Math.PI * 2 * i / 5 - Math.PI / 2;
            double l = a - Math.PI / 5;
            double r = a + Math.PI / 5;
            double tx = x + Math.cos(a) * size;
            double ty = y + Math.sin(a) * size;
            double lx = x + Math.cos(l) * size * 0.42;
            double ly = y + Math.sin(l) * size * 0.42;
            double rx = x + Math.cos(r) * size * 0.42;
            double ry = y + Math.sin(r) * size * 0.42;
            for (int face = -1; face <= 1; face += 2) {
                Mesh.triangle(Mesh.shade(color, 1.1F), x, y, z + face * size * 0.28, lx, ly, z, tx, ty, z);
                Mesh.triangle(Mesh.shade(color, 0.82F), x, y, z + face * size * 0.28, tx, ty, z, rx, ry, z);
            }
        }
    }

    static void auraReal(Loadout loadout, float age) {
        int color = loadout.color(Slot.AURA);
        switch (loadout.item(Slot.AURA)) {
            case 1:
                for (int i = 0; i < 4; i++) {
                    double angle = age * 0.07 + i * Math.PI / 2;
                    double y = 8 + Math.sin(age * 0.1 + i * 1.7) * 6;
                    ball(Mesh.blend(color, 0xFFFFFFFF, 0.5F), Math.cos(angle) * 11, y, Math.sin(angle) * 11, 0.8);
                    ball(Mesh.alpha(color, 0.3F), Math.cos(angle) * 11, y, Math.sin(angle) * 11, 1.5);
                    for (int tail = 1; tail <= 3; tail++) {
                        double past = angle - tail * 0.16;
                        double py = 8 + Math.sin(age * 0.1 + i * 1.7 - tail * 0.23) * 6;
                        gem(Mesh.alpha(color, (float) (0.6 - tail * 0.14)), Math.cos(past) * 11, py,
                                Math.sin(past) * 11, 0.75 - tail * 0.16, 0.75 - tail * 0.16);
                    }
                }
                break;
            case 2:
                washer(Mesh.blend(color, 0xFFFFFFFF, 0.55F), 22.5, 9.6, 10.4);
                washer(Mesh.alpha(color, 0.45F), 22.55, 8.8, 11.2);
                washer(Mesh.alpha(color, 0.18F), 22.6, 7.6, 12.4);
                tube(Mesh.alpha(color, 0.35F), 20, 0, 22.5, 0, 10, 0, 20.9, 0, 10);
                for (int i = 0; i < 6; i++) {
                    double angle = age * 0.05 + i * Math.PI / 3;
                    double rise = (age * 0.2 + i * 1.7) % 6;
                    gem(Mesh.alpha(color, (float) (1 - rise / 6.5)), Math.cos(angle) * 10, 21.5 - rise,
                            Math.sin(angle) * 10, 0.4, 0.8);
                }
                break;
            case 3:
                for (int i = 0; i < 14; i++) {
                    double fall = (age * 0.35 + i * 5.3) % 34;
                    double angle = i * 2.4 + age * 0.01;
                    double radius = 7 + i % 4 * 2;
                    double x = Math.cos(angle) * radius;
                    double y = -10 + fall;
                    double z = Math.sin(angle) * radius;
                    double turn = age * 0.04 + i;
                    for (int arm = 0; arm < 3; arm++) {
                        double a = turn + Math.PI * arm / 3;
                        double dx = Math.cos(a) * 1.05;
                        double dy = Math.sin(a) * 1.05;
                        rod(Mesh.alpha(color, 0.9F), 3, x - dx, y - dy, z, x + dx, y + dy, z, 0.13, 0.13);
                    }
                    gem(0xFFF7F8FC, x, y, z, 0.3, 0.3);
                }
                break;
            case 4:
                for (int i = 0; i < 6; i++) {
                    double rise = (age * 0.22 + i * 5.7) % 34;
                    double angle = i * 1.05 + age * 0.015;
                    heart(Mesh.alpha(color, (float) (1 - rise / 38)), Math.cos(angle) * 10, 22 - rise,
                            Math.sin(angle) * 10, 1.45);
                }
                break;
            case 5:
                for (int i = 0; i < 20; i++) {
                    double rise = (age * 0.45 + i * 3.1) % 12;
                    double angle = i * 0.3142 + Math.sin(age * 0.05 + i) * 0.2;
                    double radius = 7.5 - rise * 0.2;
                    double size = 1.15 * (1 - rise / 13);
                    int tone = Mesh.blend(0xFFFFE27A, color, (float) (rise / 9));
                    double x = Math.cos(angle) * radius;
                    double z = Math.sin(angle) * radius;
                    gem(Mesh.alpha(tone, (float) (0.75 * (1 - rise / 14))), x, 23 - rise, z, size, size * 3);
                    gem(Mesh.alpha(0xFFFFF3C4, (float) (1 - rise / 12)), x, 23.2 - rise, z, size * 0.45, size * 1.4);
                }
                break;
            case 6:
                for (int i = 0; i < 9; i++) {
                    double angle = i * 2.4 + age * 0.012;
                    double radius = 9 + i % 3 * 2.2;
                    double size = Math.max(0.3, 1.8 * Math.abs(Math.sin(age * 0.09 + i * 1.9)));
                    star(color, Math.cos(angle) * radius, -9 + i * 3.8 % 31, Math.sin(angle) * radius, size);
                }
                break;
            case 7:
                for (int strand = 0; strand < 2; strand++) {
                    int tone = strand == 0 ? color : Mesh.blend(color, 0xFFFFFFFF, 0.5F);
                    for (int i = 0; i < 36; i++) {
                        double a = age * 0.09 + i * 0.25 + strand * Math.PI;
                        double b = a + 0.25;
                        double y = 22 - i * 0.875;
                        double ny = y - 0.875;
                        double wide = 1.5 * (1 - i / 40.0);
                        Mesh.quad(Mesh.alpha(tone, (float) (0.9 - i * 0.019)), Math.cos(a) * 9.5, y, Math.sin(a) * 9.5,
                                Math.cos(b) * 9.5, ny, Math.sin(b) * 9.5, Math.cos(b) * 9.5, ny - wide,
                                Math.sin(b) * 9.5, Math.cos(a) * 9.5, y - wide, Math.sin(a) * 9.5);
                    }
                }
                break;
            case 8:
                for (int i = 0; i < 10; i++) {
                    double rise = (age * 0.18 + i * 3.7) % 32;
                    double angle = i * 2.1 + Math.sin(age * 0.04 + i) * 0.5;
                    double size = 0.75 + i % 3 * 0.4;
                    double x = Math.cos(angle) * 10;
                    double y = 22 - rise;
                    double z = Math.sin(angle) * 10;
                    for (int ring = 0; ring < 4; ring++) {
                        double a = -Math.PI / 2 + Math.PI * ring / 4;
                        double b = a + Math.PI / 4;
                        tube(Mesh.alpha(color, 0.3F), 8, x, y + Math.sin(a) * size, z, Math.cos(a) * size, x,
                                y + Math.sin(b) * size, z, Math.cos(b) * size);
                    }
                    gem(0xC0FFFFFF, x - size * 0.45, y - size * 0.45, z - size * 0.6, size * 0.22, size * 0.22);
                }
                break;
            default:
                break;
        }
    }

    static void aura(Loadout loadout, float age) {
        if (Extras.aura(loadout.item(Slot.AURA), loadout.color(Slot.AURA), age)) {
            return;
        }
        if (!loadout.pixel(Slot.AURA)) {
            auraReal(loadout, age);
            return;
        }
        int color = loadout.color(Slot.AURA);
        switch (loadout.item(Slot.AURA)) {
            case 1:
                for (int i = 0; i < 4; i++) {
                    double angle = age * 0.07 + i * Math.PI / 2;
                    double y = 8 + Math.sin(age * 0.1 + i * 1.7) * 6;
                    Mesh.box(color, Math.cos(angle) * 11 - 0.8, y, Math.sin(angle) * 11 - 0.8, 1.6, 1.6, 1.6);
                }
                break;
            case 2:
                Mesh.ring(color, 22.5, 10, 0.9, 40, age * 0.03);
                break;
            case 3:
                for (int i = 0; i < 14; i++) {
                    double fall = (age * 0.35 + i * 5.3) % 34;
                    double angle = i * 2.4 + age * 0.01;
                    double radius = 7 + i % 4 * 2;
                    Mesh.box(Mesh.alpha(color, 0.85F), Math.cos(angle) * radius, -10 + fall,
                            Math.sin(angle) * radius, 0.7, 0.7, 0.7);
                }
                break;
            case 4:
                for (int i = 0; i < 6; i++) {
                    double rise = (age * 0.22 + i * 5.7) % 34;
                    double angle = i * 1.05 + age * 0.015;
                    double x = Math.cos(angle) * 10;
                    double y = 22 - rise;
                    double z = Math.sin(angle) * 10;
                    int tone = Mesh.alpha(color, (float) (1 - rise / 38));
                    Mesh.box(tone, x - 1.2, y, z - 0.4, 1.1, 1.1, 0.8);
                    Mesh.box(tone, x + 0.1, y, z - 0.4, 1.1, 1.1, 0.8);
                    Mesh.box(tone, x - 0.9, y + 0.9, z - 0.4, 1.8, 0.8, 0.8);
                    Mesh.box(tone, x - 0.4, y + 1.7, z - 0.4, 0.8, 0.7, 0.8);
                }
                break;
            case 5:
                for (int i = 0; i < 22; i++) {
                    double rise = (age * 0.45 + i * 3.1) % 12;
                    double angle = i * 0.2856 + Math.sin(age * 0.05 + i) * 0.2;
                    double radius = 7.5 - rise * 0.2;
                    double size = 1.7 * (1 - rise / 13);
                    int tone = Mesh.blend(0xFFFFE27A, color, (float) (rise / 9));
                    Mesh.box(Mesh.alpha(tone, (float) (1 - rise / 14)), Math.cos(angle) * radius - size / 2,
                            23 - rise, Math.sin(angle) * radius - size / 2, size, size, size);
                }
                break;
            case 6:
                for (int i = 0; i < 9; i++) {
                    double angle = i * 2.4 + age * 0.012;
                    double radius = 9 + i % 3 * 2.2;
                    double x = Math.cos(angle) * radius;
                    double y = -9 + i * 3.8 % 31;
                    double z = Math.sin(angle) * radius;
                    double size = Math.max(0.15, 1.5 * Math.abs(Math.sin(age * 0.09 + i * 1.9)));
                    Mesh.box(color, x - size, y - 0.2, z - 0.2, size * 2, 0.4, 0.4);
                    Mesh.box(color, x - 0.2, y - size, z - 0.2, 0.4, size * 2, 0.4);
                    Mesh.box(color, x - 0.2, y - 0.2, z - size, 0.4, 0.4, size * 2);
                }
                break;
            case 7:
                for (int strand = 0; strand < 2; strand++) {
                    for (int i = 0; i < 18; i++) {
                        double angle = age * 0.09 + i * 0.5 + strand * Math.PI;
                        double size = 1.3 - i * 0.05;
                        int tone = strand == 0 ? color : Mesh.shade(color, 0.6F);
                        Mesh.box(tone, Math.cos(angle) * 9.5 - size / 2, 22 - i * 1.75, Math.sin(angle) * 9.5
                                - size / 2, size, size, size);
                    }
                }
                break;
            case 8:
                for (int i = 0; i < 10; i++) {
                    double rise = (age * 0.18 + i * 3.7) % 32;
                    double angle = i * 2.1 + Math.sin(age * 0.04 + i) * 0.5;
                    double size = 1 + i % 3 * 0.6;
                    Mesh.box(Mesh.alpha(color, 0.35F), Math.cos(angle) * 10 - size / 2, 22 - rise,
                            Math.sin(angle) * 10 - size / 2, size, size, size);
                    Mesh.box(0xA0FFFFFF, Math.cos(angle) * 10 - size / 2, 22 - rise, Math.sin(angle) * 10 - size / 2,
                            size * 0.3, size * 0.3, size * 0.3);
                }
                break;
            default:
                break;
        }
    }
}
