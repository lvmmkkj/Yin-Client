package com.yinclient.module.impl.visual.cosmetics;

import static com.yinclient.module.impl.visual.cosmetics.Primitives.*;

/** Os itens de cabeça e de rosto. */
final class HeadModels {

    private HeadModels() {
    }

    static void head(Loadout loadout, float age) {
        if (Extras.head(loadout.item(Slot.HEAD), loadout.color(Slot.HEAD), age)) {
            return;
        }
        if (loadout.pixel(Slot.HEAD)) {
            headBlocks(loadout, age);
            return;
        }
        int color = loadout.color(Slot.HEAD);
        switch (loadout.item(Slot.HEAD)) {
            case 1: {
                double y = -11.6 + Math.sin(age * 0.1F) * 0.4;
                tube(color, 20, 0, y, 0, 4.8, 0, y - 0.8, 0, 4.8);
                tube(Mesh.shade(color, 0.8F), 20, 0, y, 0, 3.7, 0, y - 0.8, 0, 3.7);
                washer(Mesh.blend(color, 0xFFFFFFFF, 0.45F), y - 0.8, 3.7, 4.8);
                washer(Mesh.shade(color, 0.7F), y, 3.7, 4.8);
                washer(Mesh.alpha(color, 0.28F), y - 0.4, 2.8, 5.9);
                break;
            }
            case 2:
                crown(color);
                break;
            case 3: {
                int brim = Mesh.shade(color, 0.82F);
                tube(brim, 20, 0, -8.5, 0, 6.4, 0, -9.2, 0, 6.4);
                washer(brim, -9.2, 0, 6.4);
                washer(Mesh.shade(color, 0.6F), -8.5, 0, 6.4);
                tube(color, 20, 0, -9.2, 0, 4, 0, -15.6, 0, 4.4);
                washer(Mesh.shade(color, 1.12F), -15.6, 0, 4.4);
                tube(Mesh.shade(color, 0.36F), 20, 0, -9.2, 0, 4.12, 0, -10.9, 0, 4.18);
                Mesh.box(0xFFF5E6B0, -1, -10.8, -4.4, 2, 1.5, 0.3);
                Mesh.box(Mesh.shade(color, 0.36F), -0.5, -10.4, -4.45, 1, 0.7, 0.2);
                break;
            }
            case 4:
                for (int side = -1; side <= 1; side += 2) {
                    for (int i = 0; i < 8; i++) {
                        double t = i / 8.0;
                        double u = (i + 1) / 8.0;
                        tube(Mesh.shade(color, (float) (0.72 + t * 0.55)), 8, side * bez(2.6, 6.6, 5.4, t),
                                bez(-8.3, -9, -13.8, t), -1, 1.4 - t * 1.25, side * bez(2.6, 6.6, 5.4, u),
                                bez(-8.3, -9, -13.8, u), -1, 1.4 - u * 1.25);
                    }
                }
                break;
            case 5:
                for (int side = -1; side <= 1; side += 2) {
                    prism(color, new double[]{side * 0.9, -8.4, side * 2.5, -11.3, side * 3.9, -12.6,
                            side * 4.4, -11.2, side * 4.6, -8.4}, -1.8, -0.4);
                    shape(0xFFF2A7B8, new double[]{side * 1.9, -8.8, side * 3, -10.8, side * 3.8, -11.5,
                            side * 4, -8.8}, -1.86);
                }
                break;
            case 6: {
                Mesh.box(color, -4.7, -9.4, -4.7, 9.4, 2, 9.4);
                Mesh.box(Mesh.shade(color, 1.06F), -4.1, -10.4, -4.1, 8.2, 1, 8.2);
                Mesh.box(Mesh.shade(color, 1.12F), -3, -11, -3, 6, 0.6, 6);
                ball(Mesh.shade(color, 0.75F), 0, -11.1, 0, 0.8);
                int visor = Mesh.shade(color, 0.72F);
                Mesh.quad(visor, -4.3, -7.9, -4.7, 4.3, -7.9, -4.7, 3.4, -7.6, -7.4, -3.4, -7.6, -7.4);
                Mesh.quad(Mesh.shade(visor, 0.85F), -3.4, -7.6, -7.4, 3.4, -7.6, -7.4, 1.7, -7.5, -8.5, -1.7, -7.5, -8.5);
                Mesh.box(Mesh.blend(color, 0xFFFFFFFF, 0.75F), -1.2, -9.3, -4.85, 2.4, 1.4, 0.2);
                break;
            }
            case 7: {
                for (int i = 0; i < 4; i++) {
                    double t = i / 4.0;
                    double u = (i + 1) / 4.0;
                    tube(Mesh.shade(color, 1 - i * 0.04F), 16, bez(0, 0, 6.2, t), bez(-9.4, -17.5, -13.6, t), 0,
                            4.5 - t * 3.8, bez(0, 0, 6.2, u), bez(-9.4, -17.5, -13.6, u), 0, 4.5 - u * 3.8);
                }
                for (int i = 0; i < 20; i++) {
                    double a = Math.PI * 2 * i / 20;
                    Mesh.box(Mesh.shade(0xFFF7F8FC, 1 - (i % 2) * 0.07F), Math.cos(a) * 4.5 - 1, -9.9 + (i % 2) * 0.3,
                            Math.sin(a) * 4.5 - 1, 2, 1.8, 2);
                }
                ball(0xFFF7F8FC, 6.4, -13.2, 0, 1.6);
                break;
            }
            case 8: {
                int brim = Mesh.shade(color, 0.7F);
                tube(brim, 20, 0, -8.5, 0, 7.4, 0, -9, 0, 7.4);
                washer(brim, -9, 0, 7.4);
                washer(Mesh.shade(color, 0.5F), -8.5, 0, 7.4);
                for (int i = 0; i < 6; i++) {
                    double t = i / 6.0;
                    double u = (i + 1) / 6.0;
                    tube(Mesh.shade(color, 1 - i * 0.03F), 16, bez(0, -0.6, 4.8, t), bez(-9, -17.5, -17, t),
                            bez(0, 0, 2, t), 4.5 - t * 4.35, bez(0, -0.6, 4.8, u), bez(-9, -17.5, -17, u),
                            bez(0, 0, 2, u), 4.5 - u * 4.35);
                }
                tube(0xFF6B4A86, 20, 0, -9, 0, 4.75, 0, -10.4, 0, 4.4);
                Mesh.box(0xFFF5C84C, -1.1, -10.5, -4.75, 2.2, 1.5, 0.3);
                Mesh.box(0xFF6B4A86, -0.5, -10.1, -4.8, 1, 0.7, 0.2);
                break;
            }
            case 9:
                for (int i = 0; i < 12; i++) {
                    double a = Math.PI * i / 12;
                    double b = Math.PI * (i + 1) / 12;
                    double ax = Math.cos(a) * 4.9;
                    double ay = -5 - Math.sin(a) * 4.5;
                    double bx = Math.cos(b) * 4.9;
                    double by = -5 - Math.sin(b) * 4.5;
                    prism(0xFF2B2E3A, new double[]{ax, ay, bx, by, bx * 1.12, by - Math.sin(b) * 0.5,
                            ax * 1.12, ay - Math.sin(a) * 0.5}, -0.8, 0.8);
                }
                for (int side = -1; side <= 1; side += 2) {
                    Mesh.box(0xFF2B2E3A, side * 4.7 - 0.5, -6.6, -2.2, 1, 4.6, 4.4);
                    Mesh.box(color, side * 5.5 - 0.5, -6.2, -1.8, 1, 3.8, 3.6);
                    Mesh.box(Mesh.blend(color, 0xFFFFFFFF, 0.45F), side * 6.05 - 0.1, -5.2, -0.8, 0.2, 1.8, 1.6);
                }
                stroke(0xFF2B2E3A, -5.2, -2.6, -4.4, -2, 0.7, 0.5, -3.2);
                Mesh.box(0xFF2B2E3A, -5.2, -2.7, -5, 0.5, 0.5, 3);
                ball(color, -4.7, -2.4, -5.2, 0.75);
                break;
            case 10:
                for (int side = -1; side <= 1; side += 2) {
                    double sway = Math.sin(age * 0.07 + side) * 0.35;
                    prism(color, new double[]{side * 1.2, -8.4, side * 0.8, -11.6, side * 1.1 + sway, -14.8,
                            side * 2.1 + sway, -16.4, side * 3.2 + sway, -15, side * 3.5, -11.6, side * 3,
                            -8.4}, -0.9, 0.3);
                    shape(0xFFF2A7B8, new double[]{side * 1.8, -9, side * 1.6, -11.8, side * 1.8 + sway, -14.4,
                            side * 2.2 + sway, -15.1, side * 2.7 + sway, -14.4, side * 2.8, -11.8, side * 2.5,
                            -9}, -0.96);
                }
                break;
            case 11:
                for (int side = -1; side <= 1; side += 2) {
                    prism(Mesh.shade(color, 0.82F), new double[]{2.4, -8.4, 2.4 + side * 1.2, -6.2,
                            2.4 + side * 2.6, -6.4, 2.4 + side * 1, -8.8}, -2.9, -2.5);
                    prism(color, new double[]{2.4, -9.4, 2.4 + side * 1.8, -11.4, 2.4 + side * 3.5, -11.2,
                            2.4 + side * 3.9, -9.6, 2.4 + side * 3.3, -7.9, 2.4 + side * 1.8, -8}, -3.4, -2.4);
                    shape(Mesh.shade(color, 0.72F), new double[]{2.4 + side * 0.6, -9.2, 2.4 + side * 2.6, -10.1,
                            2.4 + side * 2.4, -9}, -3.46);
                }
                ball(Mesh.shade(color, 0.85F), 2.4, -9, -3, 1.1);
                break;
            case 12:
                for (int i = 0; i < 4; i++) {
                    double along = i < 2 ? 0 : 1;
                    double at = i % 2 == 0 ? -4.4 : 4.4;
                    Mesh.box(0xFF3E7C4A, along == 0 ? -4.6 : at - 0.25, -8.9, along == 0 ? at - 0.25 : -4.6,
                            along == 0 ? 9.2 : 0.5, 0.5, along == 0 ? 0.5 : 9.2);
                }
                for (int i = 0; i < 12; i++) {
                    double a = Math.PI * 2 * i / 12;
                    double reach = 4.55 / Math.max(Math.abs(Math.cos(a)), Math.abs(Math.sin(a)));
                    double x = Math.cos(a) * reach;
                    double z = Math.sin(a) * reach;
                    if (i % 2 == 1) {
                        Mesh.box(0xFF5DA864, x - 0.8, -8.9, z - 0.8, 1.6, 0.4, 1.6);
                    } else {
                        int petals = i % 4 == 0 ? color : Mesh.blend(color, 0xFFFFFFFF, 0.65F);
                        double size = i == 8 || i == 10 ? 1.25 : 1;
                        Mesh.box(petals, x - size * 1.1, -9.3 - size * 0.4, z - 0.45, size * 2.2, size * 0.8, 0.9);
                        Mesh.box(petals, x - 0.45, -9.3 - size * 0.4, z - size * 1.1, 0.9, size * 0.8, size * 2.2);
                        Mesh.box(petals, x - 0.45, -9.3 - size * 1.1, z - 0.45, 0.9, size * 2.2, 0.9);
                        ball(0xFFFFD84A, x * 1.1, -9.3, z * 1.1, 0.55);
                    }
                }
                break;
            case 13:
                for (int side = -1; side <= 1; side += 2) {
                    double bob = Math.sin(age * 0.18 + side * 1.5) * 0.7;
                    for (int i = 0; i < 5; i++) {
                        double t = i / 5.0;
                        double u = (i + 1) / 5.0;
                        tube(0xFF4A4E5E, 6, side * bez(1.6, 1.4, 3.4, t) + bob * t, bez(-8.4, -12, -13.4, t), 0,
                                0.28, side * bez(1.6, 1.4, 3.4, u) + bob * u, bez(-8.4, -12, -13.4, u), 0, 0.28);
                    }
                    ball(color, side * 3.4 + bob, -13.9, 0, 1.15);
                    ball(Mesh.alpha(color, 0.25F), side * 3.4 + bob, -13.9, 0, 1.8);
                }
                break;
            default:
                break;
        }
    }

    /** Coroa lisa: quatro paredes com o topo em arcos, rentes à cabeça. */
    static void crown(int color) {
        for (int wall = 0; wall < 4; wall++) {
            float light = wall == 0 ? 1.0F : wall == 2 ? 0.86F : 0.76F;
            double sign = wall < 2 ? -1 : 1;
            boolean along = wall % 2 == 0;
            for (int i = 0; i < 12; i++) {
                double u = -4.6 + i * 9.2 / 12;
                double v = u + 9.2 / 12;
                double top = -9.1 - 2.5 * Math.pow(Math.abs(Math.cos(u * Math.PI / 4.6)), 4);
                double next = -9.1 - 2.5 * Math.pow(Math.abs(Math.cos(v * Math.PI / 4.6)), 4);
                int tone = Mesh.shade(color, light * (float) (0.94 + 0.1 * Math.sin(i * 0.8)));
                double d = sign * 4.55;
                if (along) {
                    Mesh.quad(tone, u, top, d, v, next, d, v, -7.7, d, u, -7.7, d);
                    rod(Mesh.blend(color, 0xFFFFFFFF, 0.5F), 4, u, top, d, v, next, d, 0.2, 0.2);
                } else {
                    Mesh.quad(tone, d, top, u, d, next, v, d, -7.7, v, d, -7.7, u);
                    rod(Mesh.blend(color, 0xFFFFFFFF, 0.5F), 4, d, top, u, d, next, v, 0.2, 0.2);
                }
            }
        }
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                if (x != 0 || z != 0) {
                    gem(Mesh.blend(color, 0xFFFFFFFF, 0.35F), x * 4.55, -11.9, z * 4.55, 0.6, 0.7);
                }
            }
        }
        for (int side = -1; side <= 1; side += 2) {
            rod(Mesh.shade(color, 0.7F), 5, -4.6, -7.8, side * 4.6, 4.6, -7.8, side * 4.6, 0.3, 0.3);
            rod(Mesh.shade(color, 0.7F), 5, side * 4.6, -7.8, -4.6, side * 4.6, -7.8, 4.6, 0.3, 0.3);
            gem(0xFF4C8DF0, side * 2.4, -8.7, -4.7, 0.55, 0.7);
        }
        gem(0xFFE0455A, 0, -9.1, -4.75, 0.8, 1);
    }

    /** Contorno fechado {x, y...} feito de haste, para armações. */
    static void loop(int color, double[] p, double z, double radius) {
        int n = p.length / 2;
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            rod(color, 5, p[i * 2], p[i * 2 + 1], z, p[j * 2], p[j * 2 + 1], z, radius, radius);
        }
    }

    /** Elipse (power 1) ou retângulo arredondado (power menor) em 16 pontos. */
    static double[] oval(double cx, double cy, double rx, double ry, double power) {
        double[] p = new double[32];
        for (int i = 0; i < 16; i++) {
            double a = Math.PI * 2 * (i + 0.5) / 16;
            p[i * 2] = cx + Math.signum(Math.cos(a)) * Math.pow(Math.abs(Math.cos(a)), power) * rx;
            p[i * 2 + 1] = cy + Math.signum(Math.sin(a)) * Math.pow(Math.abs(Math.sin(a)), power) * ry;
        }
        return p;
    }

    /** Os óculos "Thug Life": desenhados em quadradinhos, à frente do cabelo, com o brilho em diagonal. */
    static void thugLife(int color) {
        for (int[] run : new int[][]{{0, 18, 0}, {1, 7, 1}, {10, 7, 1}, {2, 6, 2}, {11, 6, 2}, {3, 4, 3}, {12, 4, 3}}) {
            Mesh.box(color, -4.5 + run[0] * 0.5, -4.9 + run[2] * 0.5, -4.8, run[1] * 0.5, 0.5, 0.3);
        }
        for (int[] glint : new int[][]{{2, 1}, {4, 1}, {3, 2}, {5, 2}, {11, 1}, {13, 1}, {12, 2}, {14, 2}}) {
            Mesh.box(0xFFFFFFFF, -4.5 + glint[0] * 0.5, -4.9 + glint[1] * 0.5, -4.85, 0.5, 0.5, 0.05);
        }
        Mesh.box(color, -4.85, -4.9, -4.8, 0.35, 0.5, 4.8);
        Mesh.box(color, 4.5, -4.9, -4.8, 0.35, 0.5, 4.8);
    }

    static void faceReal(Loadout loadout, float age) {
        int color = loadout.color(Slot.FACE);
        switch (loadout.item(Slot.FACE)) {
            case 2:
                thugLife(color);
                break;
            case 1: {
                for (int side = -1; side <= 1; side += 2) {
                    double[] lens = oval(side * 2.1, -4.1, 1.65, 1.25, 1);
                    shape(0x48A9D8FF, lens, -4.42);
                    loop(color, lens, -4.5, 0.22);
                    stroke(0x70FFFFFF, side * 2.1 - 1, -4.2, side * 2.1 - 0.2, -4.9, 0.3, 0.2, -4.52);
                    rod(color, 5, side * 3.7, -4.5, -4.5, side * 4.35, -4.7, -4.1, 0.2, 0.2);
                    rod(color, 5, side * 4.35, -4.7, -4.1, side * 4.35, -4.5, 0, 0.2, 0.2);
                    rod(color, 5, side * 4.35, -4.5, 0, side * 4.25, -3.4, 0.9, 0.2, 0.14);
                }
                rod(color, 5, -0.55, -4.4, -4.55, 0, -4.9, -4.65, 0.18, 0.18);
                rod(color, 5, 0, -4.9, -4.65, 0.55, -4.4, -4.55, 0.18, 0.18);
                break;
            }
            case 3: {
                double scan = Math.sin(age * 0.15F) * 3.6;
                for (int i = 0; i < 12; i++) {
                    double x = -4.5 + i * 0.75;
                    double next = x + 0.75;
                    double z = -5.1 + x * x * 0.03;
                    double nz = -5.1 + next * next * 0.03;
                    double shine = Math.max(0, 1 - Math.abs(x + 0.4 - scan) / 1.4);
                    int tone = Mesh.blend(Mesh.alpha(color, 0.7F), 0xFFFFFFFF, (float) shine);
                    Mesh.quad(Mesh.shade(tone, 1.15F), x, -5.4, z + 0.25, next, -5.4, nz + 0.25, next, -4.3, nz, x, -4.3, z);
                    Mesh.quad(Mesh.shade(tone, 0.85F), x, -4.3, z, next, -4.3, nz, next, -3.1, nz + 0.25, x, -3.1, z + 0.25);
                    rod(Mesh.shade(color, 0.55F), 4, x, -5.4, z + 0.25, next, -5.4, nz + 0.25, 0.22, 0.22);
                    rod(Mesh.shade(color, 0.55F), 4, x, -3.1, z + 0.25, next, -3.1, nz + 0.25, 0.18, 0.18);
                }
                for (int side = -1; side <= 1; side += 2) {
                    rod(Mesh.shade(color, 0.45F), 6, side * 4.5, -4.3, -4.3, side * 4.4, -4.3, -0.4, 0.4, 0.3);
                    gem(Mesh.blend(color, 0xFFFFFFFF, 0.4F), side * 4.75, -4.3, -4.1, 0.5, 0.5);
                }
                break;
            }
            case 4: {
                for (int i = 0; i < 10; i++) {
                    double x = -4.25 + i * 0.85;
                    double next = x + 0.85;
                    double z = -5.15 + x * x * 0.045;
                    double nz = -5.15 + next * next * 0.045;
                    for (int fold = 0; fold < 3; fold++) {
                        double y = -3.1 + fold * 1.05;
                        double low = y + 1.05;
                        Mesh.quad(Mesh.shade(color, (float) (1.14 - fold * 0.13)), x, y, z + 0.3, next, y, nz + 0.3, next,
                                low, nz, x, low, z);
                    }
                }
                for (int side = -1; side <= 1; side += 2) {
                    rod(Mesh.shade(color, 1.4F), 4, side * 4.2, -2.8, -4.2, side * 4.3, -4, 0.2, 0.14, 0.14);
                    rod(Mesh.shade(color, 1.4F), 4, side * 4.2, -0.2, -4.2, side * 4.3, -3, 0.2, 0.14, 0.14);
                }
                break;
            }
            case 5: {
                double[] glass = oval(2.1, -4.1, 1.5, 1.5, 1);
                shape(0x48A9D8FF, glass, -4.42);
                loop(color, glass, -4.5, 0.28);
                stroke(0x80FFFFFF, 1.1, -4.1, 2, -5.1, 0.35, 0.2, -4.52);
                for (int i = 0; i < 9; i++) {
                    double t = i / 8.0;
                    gem(color, bez(3.5, 3.4, 4.4, t), bez(-3.6, 0.4, -0.4, t), -4.45, 0.22, 0.22);
                }
                break;
            }
            case 6:
                for (int side = -1; side <= 1; side += 2) {
                    for (int i = 0; i < 8; i++) {
                        double t = i / 8.0;
                        double u = (i + 1) / 8.0;
                        rod(Mesh.shade(color, (float) (1.1 - t * 0.2)), 7, side * bez(0, 2.6, 3.3, t),
                                bez(-2.35, -1, -3.3, t), -4.4, side * bez(0, 2.6, 3.3, u), bez(-2.35, -1, -3.3, u),
                                -4.4, 0.68 - t * 0.55, 0.68 - u * 0.55);
                    }
                }
                break;
            default:
                break;
        }
    }

    /** Placa de cantos arredondados com espessura. */
    static void pad(int color, double cx, double cy, double halfW, double halfH, double z0, double z1) {
        prism(color, oval(cx, cy, halfW, halfH, 0.45), z0, z1);
    }

    /** Acessórios em blocos, do estilo Pixel. */
    static void headBlocks(Loadout loadout, float age) {
        int color = loadout.color(Slot.HEAD);
        switch (loadout.item(Slot.HEAD)) {
            case 1:
                Mesh.ring(color, -12 + Math.sin(age * 0.1F) * 0.4, 4, 1, 28, 0);
                break;
            case 2: {
                // Aro rente à cabeça e pontas em degraus de blocos.
                Mesh.box(color, -4.6, -9.2, -4.6, 9.2, 1.6, 0.7);
                Mesh.box(color, -4.6, -9.2, 3.9, 9.2, 1.6, 0.7);
                Mesh.box(color, -4.6, -9.2, -3.9, 0.7, 1.6, 7.8);
                Mesh.box(color, 3.9, -9.2, -3.9, 0.7, 1.6, 7.8);
                int shine = Mesh.blend(color, 0xFFFFFFFF, 0.35F);
                for (int x = -1; x <= 1; x++) {
                    for (int z = -1; z <= 1; z++) {
                        if (x != 0 || z != 0) {
                            boolean corner = x != 0 && z != 0;
                            double px = x * 3.95;
                            double pz = z * 3.95;
                            Mesh.box(color, px - 0.65, -10.4, pz - 0.65, 1.3, 1.2, 1.3);
                            if (corner) {
                                Mesh.box(shine, px - 0.4, -11.6, pz - 0.4, 0.8, 1.2, 0.8);
                            }
                        }
                    }
                }
                Mesh.box(0xFFE0455A, -0.6, -9, -4.8, 1.2, 1.2, 0.3);
                Mesh.box(0xFF4C8DF0, -3, -8.8, -4.75, 0.9, 0.8, 0.25);
                Mesh.box(0xFF4C8DF0, 2.1, -8.8, -4.75, 0.9, 0.8, 0.25);
                break;
            }
            case 3:
                Mesh.box(Mesh.shade(color, 0.8F), -6, -9.2, -6, 12, 0.7, 12);
                Mesh.box(color, -3.6, -16, -3.6, 7.2, 6.8, 7.2);
                Mesh.box(Mesh.shade(color, 0.35F), -3.75, -11, -3.75, 7.5, 1.5, 7.5);
                break;
            case 4:
                for (int side = -1; side <= 1; side += 2) {
                    for (int i = 0; i < 4; i++) {
                        double width = 2 - i * 0.4;
                        Mesh.box(Mesh.shade(color, 1 - i * 0.1F), side * (2.6 + i * 0.7) - width / 2,
                                -9.2 - i * 1.3, -2, width, 1.4, width);
                    }
                }
                break;
            case 5:
                for (int side = -1; side <= 1; side += 2) {
                    Mesh.triangle(color, side * 1.2, -8.1, -1, side * 4.4, -8.1, -1, side * 3.9, -12, -1);
                    Mesh.triangle(0xFFF2A7B8, side * 2, -8.4, -1.05, side * 3.8, -8.4, -1.05, side * 3.6, -10.8,
                            -1.05);
                }
                break;
            case 6:
                Mesh.box(color, -4.5, -9.8, -4.5, 9, 2.3, 9);
                Mesh.box(Mesh.shade(color, 0.75F), -3.5, -8.1, -7.6, 7, 0.6, 3.2);
                Mesh.box(Mesh.shade(color, 1.3F), -0.8, -10.4, -0.8, 1.6, 0.6, 1.6);
                break;
            case 7:
                Mesh.box(0xFFF4F5F9, -4.6, -9.3, -4.6, 9.2, 1.7, 9.2);
                for (int i = 0; i < 4; i++) {
                    double half = 3.7 - i * 0.8;
                    Mesh.box(Mesh.shade(color, 1 - i * 0.05F), -half + i * 0.9, -10.8 - i * 1.5, -half, half * 2, 1.6,
                            half * 2);
                }
                Mesh.box(0xFFF4F5F9, 2.6, -15.6, -1.3, 2.6, 2.6, 2.6);
                break;
            case 8:
                Mesh.box(Mesh.shade(color, 0.75F), -6.5, -9, -6.5, 13, 0.6, 13);
                for (int i = 0; i < 6; i++) {
                    double half = 3.8 - i * 0.62;
                    Mesh.box(Mesh.shade(color, 1 - i * 0.04F), -half + i * i * 0.1, -10.6 - i * 1.6, -half, half * 2,
                            1.7, half * 2);
                }
                Mesh.box(0xFFF5C84C, -3.9, -10.4, -3.9, 7.8, 1, 7.8);
                break;
            case 9:
                Mesh.box(0xFF23252E, -4.6, -9.4, -0.8, 9.2, 0.9, 1.6);
                for (int side = -1; side <= 1; side += 2) {
                    Mesh.box(0xFF23252E, side * 4.6 - 0.35, -9.2, -0.8, 0.7, 4, 1.6);
                    Mesh.box(color, side * 4.9 - 0.7, -6, -1.9, 1.4, 3.8, 3.8);
                }
                Mesh.box(0xFF23252E, -5.2, -2.6, -4.6, 0.5, 0.5, 3);
                Mesh.box(color, -5.4, -2.9, -5.4, 0.9, 1.1, 1);
                break;
            case 10:
                for (int side = -1; side <= 1; side += 2) {
                    double sway = Math.sin(age * 0.07 + side) * 0.35;
                    Mesh.box(color, side * 2.2 - 0.9, -12.5, -0.6, 1.8, 4.2, 1.2);
                    Mesh.box(color, side * 2.2 - 0.9 + sway, -16, -0.6, 1.8, 3.6, 1.2);
                    Mesh.box(0xFFF2A7B8, side * 2.2 - 0.4, -12, -0.75, 0.8, 3.4, 0.2);
                    Mesh.box(0xFFF2A7B8, side * 2.2 - 0.4 + sway, -15.2, -0.75, 0.8, 2.8, 0.2);
                }
                break;
            case 11:
                for (int side = -1; side <= 1; side += 2) {
                    Mesh.triangle(color, 2.4, -8.6, -2.6, 2.4 + side * 3.2, -11, -2.6, 2.4 + side * 3.2, -7.8, -2.6);
                }
                Mesh.box(Mesh.shade(color, 0.7F), 1.7, -9.4, -3.1, 1.4, 1.4, 1);
                break;
            case 12:
                for (int i = 0; i < 12; i++) {
                    double angle = Math.PI * 2 * i / 12;
                    int petal = i % 3 == 0 ? 0xFFF4F5F9 : i % 3 == 1 ? color : Mesh.shade(color, 0.65F);
                    Mesh.box(petal, Math.cos(angle) * 4.5 - 0.8, -8.9, Math.sin(angle) * 4.5 - 0.8, 1.6, 1.4, 1.6);
                }
                Mesh.ring(0xFF3E7C4A, -7.8, 4.4, 0.6, 28, 0);
                break;
            case 13:
                for (int side = -1; side <= 1; side += 2) {
                    double bob = Math.sin(age * 0.18 + side * 1.5) * 0.7;
                    for (int i = 0; i < 4; i++) {
                        Mesh.box(0xFF3A3D49, side * (1.6 + i * 0.35 + bob * i * 0.18) - 0.2, -9 - i, -0.2, 0.4, 1.1,
                                0.4);
                    }
                    Mesh.box(color, side * 3.1 + bob * 0.7 - 0.9, -13.9, -0.9, 1.8, 1.8, 1.8);
                }
                break;
            default:
                break;
        }
    }

    /** Itens presos à frente do rosto, que fica em z = -4. */
    static void face(Loadout loadout, float age) {
        if (Extras.face(loadout.item(Slot.FACE), loadout.color(Slot.FACE), age)) {
            return;
        }
        if (!loadout.pixel(Slot.FACE)) {
            faceReal(loadout, age);
            return;
        }
        int color = loadout.color(Slot.FACE);
        switch (loadout.item(Slot.FACE)) {
            case 2:
                thugLife(color);
                break;
            case 1: {
                for (int side = -1; side <= 1; side += 2) {
                    double left = side * 2.1 - 1.5;
                    Mesh.box(0x50A9D8FF, left + 0.3, -4.8, -4.3, 2.4, 1.7, 0.1);
                    Mesh.box(color, left, -5.2, -4.5, 3, 0.35, 0.35);
                    Mesh.box(color, left, -3.1, -4.5, 3, 0.35, 0.35);
                    Mesh.box(color, left, -5.2, -4.5, 0.35, 2.4, 0.35);
                    Mesh.box(color, left + 2.65, -5.2, -4.5, 0.35, 2.4, 0.35);
                    Mesh.box(color, side * 4.25 - 0.15, -4.7, -4.4, 0.3, 0.35, 4.4);
                }
                Mesh.box(color, -0.6, -4.7, -4.5, 1.2, 0.35, 0.35);
                break;
            }
            case 3: {
                float scan = (float) Math.sin(age * 0.15F);
                Mesh.box(Mesh.alpha(color, 0.65F), -4.5, -5.2, -4.55, 9, 2.1, 0.35);
                Mesh.box(0xE0FFFFFF, scan * 3.6 - 0.35, -5.2, -4.65, 0.7, 2.1, 0.1);
                for (int side = -1; side <= 1; side += 2) {
                    Mesh.box(Mesh.shade(color, 0.5F), side * 4.45 - 0.2, -5.2, -4.4, 0.4, 2.1, 4);
                }
                break;
            }
            case 4:
                Mesh.box(color, -4.3, -3, -4.4, 8.6, 3, 0.35);
                Mesh.box(Mesh.shade(color, 0.75F), -4.3, -1.7, -4.45, 8.6, 0.35, 0.1);
                for (int side = -1; side <= 1; side += 2) {
                    Mesh.box(Mesh.shade(color, 0.8F), side * 4.2 - 0.15, -2.6, -4.2, 0.3, 0.5, 4.4);
                }
                break;
            case 5:
                Mesh.box(color, 0.7, -5.3, -4.5, 3, 0.35, 0.35);
                Mesh.box(color, 0.7, -3.1, -4.5, 3, 0.35, 0.35);
                Mesh.box(color, 0.7, -5.3, -4.5, 0.35, 2.5, 0.35);
                Mesh.box(color, 3.35, -5.3, -4.5, 0.35, 2.5, 0.35);
                Mesh.box(0x50A9D8FF, 1, -5, -4.35, 2.4, 2, 0.1);
                for (int i = 0; i < 5; i++) {
                    Mesh.box(color, 3.5 + i * 0.2, -2.7 + i * 0.75, -4.45, 0.25, 0.5, 0.25);
                }
                break;
            case 6:
                for (int side = -1; side <= 1; side += 2) {
                    Mesh.box(color, side * 0.9 - 0.9, -2.5, -4.5, 1.8, 0.8, 0.5);
                    Mesh.box(color, side * 2.2 - 0.6, -2.2, -4.45, 1.2, 0.7, 0.45);
                    Mesh.box(color, side * 3 - 0.35, -2.9, -4.4, 0.7, 0.8, 0.4);
                }
                break;
            default:
                break;
        }
    }
}
