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
