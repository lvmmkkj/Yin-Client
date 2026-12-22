package com.yinclient.module.impl.visual.cosmetics;

/** Desenhos das capas: a cor de cada ponto de uma grade de 10 por 16. */
final class Pano {

    static final int COLUMNS = 10;
    static final int ROWS = 16;

    private static final String[] HEART = {
            "..........", ".##....##.", "####..####", "##########", "##########", ".########.", "..######..",
            "...####...", "....##...."};
    private static final String[] BOLT = {
            "......###.", ".....###..", "....###...", "...###....", "..######..", "....###...", "...###....",
            "..##......", ".#........"};
    private static final String[] STAR = {
            "....##....", "....##....", "...####...", "##########", ".########.", "..######..", "..######..",
            ".###..###.", ".##....##."};

    private Pano() {
    }

    /** @param style índice em {@link Slot#CAPE}, a partir de 1 */
    static int color(int style, int base, int detail, int column, int row, float age) {
        switch (style) {
            case 2:
                return Solid.shade(base, 1.15F - 0.85F * row / ROWS);
            case 3:
                return (column + row) / 3 % 2 == 0 ? base : Solid.shade(base, 0.4F);
            case 4:
                return yinYang(base, column, row);
            case 5: {
                int seed = column * 73 + row * 151;
                if (seed % 11 == 0) {
                    float twinkle = 0.6F + 0.4F * (float) Math.sin(age * 0.15F + seed);
                    return Solid.shade(0xFFFFFFFF, twinkle);
                }
                return Solid.shade(base, 0.2F + 0.25F * (seed % 5) / 5.0F);
            }
            case 6:
                return (column / 2 + row / 2) % 2 == 0 ? base : detail;
            case 7: {
                float height = 7 + 3 * (float) Math.sin(column * 1.7F + age * 0.18F)
                        + 2 * (float) Math.sin(column * 0.9F - age * 0.11F);
                float depth = row - (ROWS - height);
                if (depth < 0) {
                    return Solid.shade(base, 0.18F);
                }
                return Solid.blend(base, 0xFFFFE27A, depth / height);
            }
            case 8: {
                double wave = row + Math.sin(column * 0.8 + age * 0.12) * 1.5;
                return Math.floorMod((int) Math.floor(wave), 5) < 2 ? detail : base;
            }
            case 9: {
                float shift = (float) Math.sin(column * 0.55F + row * 0.2F + age * 0.07F);
                return Solid.shade(Solid.blend(base, detail, 0.5F + 0.5F * shift), 0.45F + 0.55F * (1 - row / (float) ROWS));
            }
            case 10:
                return stamp(HEART, column, row, 3) ? detail : base;
            case 11:
                return stamp(BOLT, column, row, 3) ? detail : base;
            case 12: {
                boolean track = column == 2 && row > 2 || column == 7 && row < 13 || row == 4 && column < 7
                        || row == 11 && column > 2;
                if (!track) {
                    return Solid.shade(base, 0.22F);
                }
                float pulse = (float) Math.sin((column + row) * 0.6F - age * 0.25F);
                return Solid.shade(base, 0.8F + 0.4F * Math.max(0, pulse));
            }
            case 13: {
                if (row >= 11) {
                    return row % 2 == 0 ? 0xFF2A1B4A : 0xFF1C1233;
                }
                double sun = Math.hypot(column + 0.5 - 5, row + 0.5 - 11);
                return sun < 3.6 ? 0xFFFFD36B : Solid.blend(0xFF3B2A77, base, row / 10.0F);
            }
            case 14:
                return Solid.hue((row / (float) ROWS + age * 0.006F) % 1.0F);
            case 15:
                return column >= 4 && column <= 5 ? detail : column == 3 || column == 6 ? Solid.shade(base, 0.55F) : base;
            case 16:
                return column == 0 || column == COLUMNS - 1 || row == 0 || row == ROWS - 1 ? detail : base;
            case 17:
                return stamp(STAR, column, row, 3) ? detail : base;
            case 18:
                return column % 3 == 1 && row % 3 == 1 ? detail : base;
            case 19:
                return row % 4 == 0 || (column + row / 4 % 2 * 2) % 5 == 0 ? Solid.shade(base, 0.45F) : base;
            case 20:
                return Math.floorMod(column - row, 6) < 3 ? detail : base;
            case 21:
                return Math.hypot(column - 4.5, row - 7) < 4.4 && Math.hypot(column - 6.5, row - 5.5) >= 3.4
                        ? detail : Solid.shade(base, 0.25F);
            case 22: {
                float drop = (row - age * 0.25F + column * 5.3F) % 8.0F;
                return Solid.shade(base, 0.15F + (drop + 8) % 8 / 8.0F);
            }
            case 23:
                return row == 9 ? detail : row > 9 ? Solid.shade(base, 0.35F) : Solid.blend(0xFF14151C, base, row / 9.0F);
            case 24: {
                float cloud = (float) (Math.sin(column * 0.7F + age * 0.05F) + Math.sin(row * 0.45F - age * 0.04F));
                return (column * 37 + row * 91) % 23 == 0 ? 0xFFFFFFFF
                        : Solid.blend(0xFF1B1040, base, 0.5F + cloud / 4);
            }
            case 25: {
                boolean shine = Math.floorMod(column + row - (int) (age * 0.35F), 22) < 3;
                return shine ? 0xFFFFF8DC : Solid.blend(0xFFB8860B, 0xFFFFD700, 1 - row / (float) ROWS);
            }
            case 26: {
                int facet = ((column + row) / 3 + Math.floorMod(column - row, 16) / 3) % 4;
                boolean glint = (column * 7 + row * 13 + (int) (age * 0.15F)) % 29 == 0;
                return glint ? 0xFFFFFFFF : Solid.blend(0xFF4CC9F0, 0xFFE0FBFF, facet / 3.0F);
            }
            case 27: {
                boolean edge = column == 0 || column == COLUMNS - 1 || row == 0 || row == ROWS - 1
                        || column + row == 12 || column - row == -3;
                return edge ? Solid.hue(((column + row) / 26.0F + age * 0.01F) % 1.0F) : 0xFF0D0E14;
            }
            case 28:
                return (column + row) % 4 == 0 || Math.floorMod(column - row, 4) == 0 ? detail : base;
            case 29: {
                double scale = Math.hypot((column + row / 4 % 2 * 2) % 4 - 1.5, row % 4);
                return scale > 1.7 && scale < 3 ? Solid.shade(base, 0.45F) : base;
            }
            case 30: {
                double spot = Math.sin(column * 1.3 + row * 0.4) + Math.sin(row * 0.9 - column * 0.6);
                return spot > 0.6 ? Solid.shade(base, 0.4F) : spot < -0.6 ? Solid.blend(base, detail, 0.35F) : base;
            }
            case 31:
                if (row >= 13) {
                    return row == 13 ? 0xFFF2F3F7 : 0xFF2F8A4A;
                }
                return column % 3 == 1 && row % 4 == 2 ? 0xFF14151C : 0xFFE5484D;
            case 32:
                return Math.floorMod((int) Math.floor(row + Math.sin(column * 0.9) * 2), 4) < 2 ? 0xFF14151C : 0xFFF2F3F7;
            case 33: {
                double swell = row + Math.sin(column * 0.7 + age * 0.1) * 1.6;
                return Math.floorMod((int) Math.floor(swell), 4) == 0 ? 0xFFE0FBFF
                        : Solid.blend(base, 0xFF06213F, (float) (swell / ROWS));
            }
            case 34: {
                float heat = (float) (Math.sin(column * 0.8 + age * 0.06) + Math.sin(row * 0.6 - age * 0.09)
                        + Math.sin((column + row) * 0.5));
                return heat > 0.8F ? 0xFFFFE27A : heat > -0.4F ? 0xFFF0631F : 0xFF3A0D08;
            }
            case 35: {
                boolean scan = Math.floorMod(row - (int) (age * 0.3F), 5) == 0;
                int tone = Solid.hue((float) (column / 20.0 + age * 0.008));
                return scan ? 0xFFFFFFFF : Solid.shade(tone, (column + row) % 2 == 0 ? 1.0F : 0.7F);
            }
            default:
                return base;
        }
    }

    private static boolean stamp(String[] art, int column, int row, int top) {
        int line = row - top;
        return line >= 0 && line < art.length && art[line].charAt(column) == '#';
    }

    /** Símbolo centrado: duas metades curvas e um ponto da cor oposta em cada. */
    private static int yinYang(int base, int column, int row) {
        double dx = column + 0.5 - 5;
        double dy = row + 0.5 - 7;
        if (Math.hypot(dx, dy) > 4.2) {
            return base;
        }
        boolean light = dx < 0;
        if (Math.hypot(dx, dy + 2.1) < 2.1) {
            light = Math.hypot(dx, dy + 2.1) >= 0.8;
        } else if (Math.hypot(dx, dy - 2.1) < 2.1) {
            light = Math.hypot(dx, dy - 2.1) < 0.8;
        }
        return light ? 0xFFF2F3F7 : 0xFF14151C;
    }
}
