package com.yinclient.module.impl.visual.cosmetics;

/** Acessórios, itens de rosto e auras feitos de blocos; o mesmo desenho nos dois estilos. */
final class Adornos {

    private Adornos() {
    }

    static boolean head(int item, int color, float age) {
        switch (item) {
            case 14: {
                // Orelhas de raposa: degraus que afinam, com o miolo claro e a ponta escura.
                for (int side = -1; side <= 1; side += 2) {
                    double x = side * 2.8;
                    Solid.box(color, x - 1.6, -9.6, -1.4, 3.2, 1.6, 1.2);
                    Solid.box(color, x - 1.1, -11, -1.3, 2.2, 1.4, 1);
                    Solid.box(Solid.shade(color, 0.35F), x - 0.6, -12.2, -1.2, 1.2, 1.2, 0.8);
                    Solid.box(0xFFFFE9D6, x - 0.7, -10.4, -1.6, 1.4, 2.2, 0.3);
                }
                return true;
            }
            case 15: {
                Solid.box(color, -6.5, -8.9, -6.5, 13, 0.9, 13);
                Solid.box(color, -4.4, -11.6, -4.4, 8.8, 2.7, 8.8);
                Solid.box(Solid.shade(color, 0.45F), -4.6, -9.9, -4.6, 9.2, 1, 9.2);
                return true;
            }
            case 16: {
                int ice = Solid.blend(color, 0xFFFFFFFF, 0.6F);
                Solid.ring(color, -9.4, 4.4, 1.2, 24, 0);
                for (int i = 0; i < 8; i++) {
                    double angle = i * Math.PI / 4;
                    double height = i % 2 == 0 ? 3.6 : 2.2;
                    double x = Math.cos(angle) * 4.4;
                    double z = Math.sin(angle) * 4.4;
                    Solid.box(ice, x - 0.55, -9.4 - height, z - 0.55, 1.1, height, 1.1);
                    double glint = 0.45 + 0.3 * Math.sin(age * 0.12 + i);
                    Solid.box(0xFFFFFFFF, x - glint / 2, -10.2 - height - glint, z - glint / 2, glint, glint, glint);
                }
                return true;
            }
            case 17: {
                Solid.box(color, -3.8, -11.2, -3.8, 7.6, 3, 7.6);
                Solid.box(color, -4.8, -14.4, -4.8, 9.6, 3.2, 9.6);
                Solid.box(Solid.shade(color, 0.85F), -3.4, -15.6, -3.4, 6.8, 1.2, 6.8);
                return true;
            }
            case 18: {
                Solid.box(color, -4.5, -9.6, -4.5, 9, 2, 9);
                Solid.box(Solid.shade(color, 0.75F), -0.8, -10.2, -4.7, 1.6, 2.8, 9.4);
                for (int side = -1; side <= 1; side += 2) {
                    Solid.box(0xFFF1E9D6, side * 5.4 - 1.1, -9.6, -1.1, 2.2, 2, 2.2);
                    Solid.box(0xFFF1E9D6, side * 6.6 - 0.8, -12, -0.8, 1.6, 2.6, 1.6);
                    Solid.box(0xFFFFFFFF, side * 6.8 - 0.45, -13.6, -0.45, 0.9, 1.7, 0.9);
                }
                return true;
            }
            case 19: {
                for (int step = 0; step < 7; step++) {
                    double half = 3.2 - step * 0.45;
                    int tone = step % 2 == 0 ? color : 0xFFF2F3F7;
                    Solid.box(tone, -half, -9.4 - step * 1.2, -half, half * 2, 1.2, half * 2);
                }
                Solid.box(0xFFFFE27A, -0.8, -18.4, -0.8, 1.6, 1.6, 1.6);
                return true;
            }
            case 20: {
                Solid.box(color, -5.8, -10.6, -5.8, 11.6, 2.4, 11.6);
                Solid.box(color, -4.4, -12.4, -4.4, 8.8, 1.8, 8.8);
                Solid.box(color, -2.6, -13.6, -2.6, 5.2, 1.2, 5.2);
                for (int side = -1; side <= 1; side += 2) {
                    Solid.box(0xFFF7F8FC, side * 3 - 1, -12.8, -3.6, 2, 0.5, 2);
                    Solid.box(0xFFF7F8FC, side * 4.6 - 0.8, -10.9, 1.6, 1.6, 0.4, 1.6);
                    Solid.box(0xFFF7F8FC, side * 2.6 - 0.8, -9.8, -6, 1.6, 1, 0.3);
                }
                return true;
            }
            case 21: {
                for (int i = 0; i < 32; i++) {
                    double angle = i * Math.PI / 16 + age * 0.03;
                    int tone = Solid.hue((float) (i / 32.0 + age * 0.01));
                    Solid.box(tone, Math.cos(angle) * 5 - 0.6, -12.4, Math.sin(angle) * 5 - 0.6, 1.2, 0.9, 1.2);
                }
                return true;
            }
            default:
                return false;
        }
    }

    static boolean face(int item, int color, float age) {
        switch (item) {
            case 7: {
                Solid.box(color, -3.4, -5.3, -4.6, 2.8, 2.4, 0.4);
                Solid.box(Solid.shade(color, 0.7F), -4.2, -5.6, -4.35, 8.4, 0.45, 0.25);
                Solid.box(Solid.shade(color, 0.7F), -4.35, -5.6, -4.2, 0.25, 0.45, 8.4);
                Solid.box(Solid.shade(color, 0.7F), 4.1, -5.6, -4.2, 0.25, 0.45, 8.4);
                return true;
            }
            case 8: {
                for (int side = -1; side <= 1; side += 2) {
                    double x = side * 2.1;
                    Solid.box(color, x - 1.5, -5.4, -4.6, 1.3, 0.7, 0.4);
                    Solid.box(color, x + 0.2, -5.4, -4.6, 1.3, 0.7, 0.4);
                    Solid.box(color, x - 1.5, -4.7, -4.6, 3, 1, 0.4);
                    Solid.box(color, x - 0.9, -3.7, -4.6, 1.8, 0.6, 0.4);
                    Solid.box(color, x - 0.35, -3.1, -4.6, 0.7, 0.5, 0.4);
                }
                Solid.box(Solid.shade(color, 0.6F), -0.6, -4.9, -4.55, 1.2, 0.35, 0.3);
                return true;
            }
            case 9: {
                Solid.box(0xF0101218, -4.4, -5.4, -4.5, 8.8, 2.4, 0.4);
                double at = Math.sin(age * 0.09) * 3.2;
                Solid.box(color, -4.2, -4.4, -4.65, 8.4, 0.35, 0.15);
                Solid.box(Solid.blend(color, 0xFFFFFFFF, 0.6F), at - 0.8, -4.65, -4.75, 1.6, 0.85, 0.15);
                Solid.box(color, -4.55, -5.2, -4.1, 0.3, 1.2, 4.1);
                Solid.box(color, 4.25, -5.2, -4.1, 0.3, 1.2, 4.1);
                return true;
            }
            case 10: {
                Solid.box(color, -0.9, -3.9, -5.6, 1.8, 1.6, 1.6);
                Solid.box(0xFFFFFFFF, -0.6, -3.7, -5.75, 0.5, 0.4, 0.2);
                return true;
            }
            case 11: {
                Solid.box(color, -4.2, -2.2, -4.6, 8.4, 2.4, 0.6);
                Solid.box(color, -3, 0.2, -4.6, 6, 1.4, 0.6);
                Solid.box(color, -1.6, 1.6, -4.6, 3.2, 1.1, 0.6);
                Solid.box(color, -4.4, -4, -4.4, 1, 2, 0.4);
                Solid.box(color, 3.4, -4, -4.4, 1, 2, 0.4);
                Solid.box(0xFF5A2A2A, -1.3, -1.6, -4.75, 2.6, 0.7, 0.2);
                return true;
            }
            case 12: {
                Solid.box(0xFFF2F3F7, -4.3, -5.3, -4.5, 8.6, 2.4, 0.3);
                Solid.box(0xE0E23B3B, -3.6, -4.9, -4.65, 2.8, 1.6, 0.2);
                Solid.box(0xE03B7BE2, 0.8, -4.9, -4.65, 2.8, 1.6, 0.2);
                return true;
            }
            case 13: {
                for (int side = -1; side <= 1; side += 2) {
                    for (int line = 0; line < 3; line++) {
                        Solid.box(color, side * 3.2 - 1.5, -3.6 + line * 0.9, -4.45, 3, 0.25, 0.2);
                    }
                }
                Solid.box(Solid.shade(color, 0.6F), -0.6, -3.5, -4.55, 1.2, 0.8, 0.3);
                return true;
            }
            case 14: {
                for (int side = -1; side <= 1; side += 2) {
                    double glow = 1.3 + Math.sin(age * 0.2) * 0.2;
                    Solid.box(0xFFFFFFFF, side * 2.1 - 0.6, -4.7, -4.5, 1.2, 0.8, 0.2);
                    Solid.box(Solid.alpha(color, 0.55F), side * 2.1 - glow, -4.3 - glow / 2, -4.6, glow * 2, glow, 0.2);
                    Solid.box(Solid.alpha(color, 0.8F), side * 2.1 - 0.35, -4.6, -16, 0.7, 0.6, 11.4);
                }
                return true;
            }
            default:
                return false;
        }
    }

    static boolean aura(int item, int color, float age) {
        switch (item) {
            case 9: {
                for (int i = 0; i < 12; i++) {
                    double fall = (age * 0.25 + i * 4.3) % 32;
                    double angle = i * 2.4 + age * 0.02;
                    double sway = Math.sin(age * 0.08 + i) * 1.5;
                    double x = Math.cos(angle) * 10 + sway;
                    double z = Math.sin(angle) * 10;
                    int tone = i % 2 == 0 ? color : Solid.shade(color, 0.65F);
                    Solid.box(tone, x - 1.5, -9 + fall, z - 0.75, 3, 0.45, 1.5);
                    Solid.box(tone, x - 0.75, -9 + fall, z - 1.5, 1.5, 0.45, 3);
                }
                return true;
            }
            case 10: {
                for (int i = 0; i < 6; i++) {
                    double rise = (age * 0.2 + i * 5.7) % 34;
                    double angle = i * 1.05 + age * 0.02;
                    double x = Math.cos(angle) * 10;
                    double y = 22 - rise;
                    double z = Math.sin(angle) * 10;
                    int tone = Solid.alpha(color, (float) (1 - rise / 38));
                    Solid.box(tone, x - 1, y, z - 0.5, 1.3, 1, 1);
                    Solid.box(tone, x, y - 3, z - 0.2, 0.3, 3.2, 0.4);
                    Solid.box(tone, x, y - 3, z - 0.2, 1.3, 0.6, 0.4);
                }
                return true;
            }
            case 11: {
                for (int i = 0; i < 5; i++) {
                    // Cada raio pisca e muda de lugar.
                    int step = (int) (age * 0.2 + i * 1.7);
                    if ((step + i) % 3 == 0) {
                        continue;
                    }
                    double angle = i * 1.2566 + step * 0.5;
                    double x = Math.cos(angle) * 10;
                    double z = Math.sin(angle) * 10;
                    double y = -6 + (step * 7 + i * 5) % 22;
                    int tone = Solid.blend(color, 0xFFFFFFFF, 0.45F);
                    for (int piece = 0; piece < 4; piece++) {
                        double shift = piece % 2 == 0 ? 0 : 1.2;
                        Solid.box(tone, x + shift, y + piece * 1.6, z, 0.5, 1.8, 0.5);
                        Solid.box(Solid.alpha(color, 0.35F), x + shift - 0.35, y + piece * 1.6, z - 0.35, 1.2, 1.8, 1.2);
                    }
                }
                return true;
            }
            case 12: {
                for (int i = 0; i < 48; i++) {
                    double far = 8 + i % 12 * 0.45;
                    double angle = i / 16 * 2.094 + i % 16 * 0.19 + age * 0.04;
                    double x = Math.cos(angle) * far;
                    double z = Math.sin(angle) * far;
                    double y = 9 + Math.sin(angle) * 4 + i % 3 * 0.6;
                    double size = 0.35 + i % 5 * 0.14;
                    int tone = Solid.blend(color, 0xFFFFFFFF, i % 4 / 3.0F);
                    Solid.box(tone, x, y, z, size, size, size);
                }
                return true;
            }
            case 13: {
                for (int i = 0; i < 30; i++) {
                    double fall = (age * 0.9 + i * 7.3) % 32;
                    double angle = i * 2.4;
                    double far = 7 + i % 5 * 1.4;
                    Solid.box(Solid.alpha(color, 0.8F), Math.cos(angle) * far, -9 + fall, Math.sin(angle) * far, 0.3, 2, 0.3);
                }
                return true;
            }
            case 14: {
                for (int i = 0; i < 12; i++) {
                    double angle = i * 2.4 + age * (0.01 + i % 3 * 0.006);
                    double far = 8 + i % 4 * 1.5;
                    double x = Math.cos(angle) * far;
                    double y = -4 + i * 2.2 + Math.sin(age * 0.07 + i) * 2;
                    double z = Math.sin(angle) * far;
                    float glow = (float) (0.5 + 0.5 * Math.sin(age * 0.15 + i * 2));
                    Solid.box(Solid.alpha(color, glow * 0.35F), x - 1, y - 1, z - 1, 2, 2, 2);
                    Solid.box(Solid.blend(color, 0xFFFFFFFF, glow), x - 0.35, y - 0.35, z - 0.35, 0.7, 0.7, 0.7);
                }
                return true;
            }
            case 15: {
                for (int i = 0; i < 36; i++) {
                    double fall = (age * 0.3 + i * 5.1) % 33;
                    double angle = i * 2.4 + age * 0.015;
                    double far = 7 + i % 5 * 1.5;
                    boolean flat = (int) (age * 0.2 + i) % 2 == 0;
                    Solid.box(Solid.hue((float) (i * 0.137)), Math.cos(angle) * far, -10 + fall, Math.sin(angle) * far,
                            flat ? 1.1 : 0.35, flat ? 0.35 : 1.1, 0.5);
                }
                return true;
            }
            case 16: {
                for (int i = 0; i < 8; i++) {
                    double angle = i * Math.PI / 4 + age * 0.04;
                    double size = 1.6 + i % 3 * 0.5;
                    double y = 9 + Math.sin(age * 0.08 + i * 1.3) * 7;
                    int tone = i % 2 == 0 ? color : Solid.shade(color, 0.7F);
                    Solid.box(tone, Math.cos(angle) * 11 - size / 2, y, Math.sin(angle) * 11 - size / 2, size, size, size);
                }
                return true;
            }
            case 17: {
                for (int i = 0; i < 70; i++) {
                    double up = i / 70.0;
                    double angle = i * 0.55 + age * 0.14;
                    double far = 5 + (1 - up) * 2 + up * 7;
                    double size = 0.6 + up * 1.2;
                    Solid.box(Solid.alpha(Solid.blend(color, 0xFFFFFFFF, (float) (up * 0.6)), 0.75F), Math.cos(angle) * far,
                            23 - up * 33, Math.sin(angle) * far, size, size, size);
                }
                return true;
            }
            default:
                return false;
        }
    }

    /** Um lado só, saindo para +x; o outro é o espelho. */
    static boolean wing(int item, int color, float age) {
        switch (item) {
            case 10: {
                // Folhas em leque.
                for (int i = 0; i < 9; i++) {
                    double angle = -0.9 + i * 0.27;
                    for (int piece = 1; piece <= 5; piece++) {
                        double far = piece * 2.6 - (i % 2) * 0.8;
                        double wide = piece == 5 ? 1.2 : 2.6;
                        Solid.box(Solid.shade(color, (float) (1.1 - i * 0.06)), Math.cos(angle) * far,
                                Math.sin(angle) * far - wide / 2, i * 0.12, 2.6, wide, 0.4);
                    }
                }
                return true;
            }
            case 11: {
                // Ossos: um braço e os dedos caindo dele.
                for (int i = 0; i < 12; i++) {
                    Solid.box(color, i * 1.2, -i * 0.65, 0, 1.6, 1.2, 1.2);
                }
                for (int finger = 1; finger <= 4; finger++) {
                    double x = finger * 3.4;
                    for (int i = 0; i < 12 - finger; i++) {
                        Solid.box(Solid.shade(color, 0.85F), x + i * 0.35, -finger * 1.8 + i * 1.1, 0.2, 0.8, 1.2, 0.8);
                    }
                }
                return true;
            }
            case 12: {
                // Cristais de gelo apontando para fora.
                for (int i = 0; i < 6; i++) {
                    double angle = -1 + i * 0.4;
                    double length = 16 - Math.abs(i - 1) * 2;
                    for (int piece = 2; piece < length; piece += 2) {
                        double wide = 2.4 * (1 - piece / (length + 2));
                        Solid.box(Solid.alpha(Solid.blend(color, 0xFFFFFFFF, (float) (piece / length)), 0.85F),
                                Math.cos(angle) * piece, Math.sin(angle) * piece - wide / 2, 0, 2.2, wide, 0.7);
                    }
                }
                return true;
            }
            case 13: {
                // Barras de arco-íris que ondulam.
                for (int i = 0; i < 12; i++) {
                    double top = -3 - Math.sin(i * 0.32) * 7 + Math.sin(age * 0.1 + i * 0.5) * 0.8;
                    double length = 6 + Math.sin(i * 0.3) * 7;
                    Solid.box(Solid.hue((float) (i / 14.0 + age * 0.008)), 0.8 + i * 1.35, top, 0, 1.15, length, 0.6);
                }
                return true;
            }
            default:
                return false;
        }
    }

    static boolean body(int item, int color, float age) {
        switch (item) {
            case 7: {
                for (int side = -1; side <= 1; side += 2) {
                    double x = side * 2;
                    Solid.box(color, x - 1.5, 1.5, 2.2, 3, 7.5, 3);
                    Solid.box(Solid.shade(color, 0.6F), x - 1, 0.5, 2.7, 2, 1, 2);
                    double flame = 3 + Math.sin(age * 0.8 + side) * 1.2;
                    Solid.box(0xE0FF8A2A, x - 1, 9, 2.7, 2, flame, 2);
                    Solid.box(0xF0FFE27A, x - 0.5, 9, 3.2, 1, flame * 0.6, 1);
                }
                Solid.box(Solid.shade(color, 0.45F), -1, 2.5, 2.1, 2, 4, 1);
                return true;
            }
            case 8: {
                Solid.box(color, -3, -4, 2.3, 6, 20, 1);
                Solid.box(color, -2, -5.2, 2.3, 4, 1.2, 1);
                Solid.box(color, -2, 16, 2.3, 4, 1.2, 1);
                Solid.box(0xFFF2F3F7, -0.5, -4.4, 3.35, 1, 20.8, 0.2);
                return true;
            }
            case 9: {
                Solid.box(color, -3.5, 7, 2.3, 7, 5.5, 1.8);
                Solid.box(color, -2.5, 4.5, 2.3, 5, 2.5, 1.8);
                Solid.box(0xFF23150C, -1.2, 7.2, 4.15, 2.4, 2.4, 0.15);
                Solid.box(0xFF6B4226, -0.7, -5, 2.8, 1.4, 9.5, 0.9);
                Solid.box(0xFF23150C, -1.3, -7, 2.7, 2.6, 2, 1.1);
                Solid.box(0xFFD9DCE4, -0.25, -5, 4.25, 0.5, 15, 0.15);
                return true;
            }
            case 10: {
                for (int side = -1; side <= 1; side += 2) {
                    Solid.box(color, side * 2.6 - 1.8, 2, 2.2, 3.6, 4, 1.2);
                    Solid.box(color, side * 5 - 1, 1, 2.2, 2, 6, 1.2);
                    Solid.box(Solid.shade(color, 0.8F), side * 1.8 - 0.8, 5.6, 2.2, 1.6, 5, 0.9);
                }
                Solid.box(Solid.shade(color, 0.65F), -1, 3, 2.3, 2, 2.2, 1.6);
                return true;
            }
            case 11: {
                for (int i = 0; i < 11; i++) {
                    Solid.box(color, -3.6 + i * 0.55, 10 - i * 0.95, 2.2, 2.4, 1.4, 1.8);
                }
                for (int arrow = 0; arrow < 3; arrow++) {
                    double x = 1.8 + arrow * 0.9;
                    Solid.box(0xFFC9A26B, x, -3.5 + arrow * 0.5, 2.8, 0.35, 4, 0.35);
                    Solid.box(0xFFF2F3F7, x - 0.45, -4.5 + arrow * 0.5, 2.8, 1.25, 1.4, 0.35);
                }
                return true;
            }
            default:
                return false;
        }
    }
}
