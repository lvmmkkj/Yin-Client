package com.yinclient.render;

import com.yinclient.staff.common.Role;
import net.minecraft.client.renderer.GlStateManager;

/**
 * O ícone de cada cargo: um selo colorido com um símbolo branco. Desenhado em meio pixel,
 * como o símbolo do client, para ficar nítido no tamanho do texto.
 */
public final class RoleBadge {

    public static final int CELLS = 16;
    /** Largura e altura ocupadas, em unidades da tela. */
    public static final int SIZE = CELLS / 2;

    public static final int EMPTY = 0;
    public static final int TOP = 1;
    public static final int BOTTOM = 2;
    public static final int GLYPH = 3;

    private static final int CORNER = 4;
    private static final int WHITE = 0xFFFFFFFF;

    private static final String[] CROWN = {
            "................",
            "................",
            "................",
            ".......##.......",
            ".......##.......",
            "..##..####..##..",
            "..##..####..##..",
            "..###.####.###..",
            "..############..",
            "..############..",
            "...##########...",
            "................",
            "...##########...",
            "................",
            "................",
            "................"};
    private static final String[] CODE = {
            "................",
            "................",
            "................",
            "................",
            ".........##.....",
            "...##....##.##..",
            "..##....##...##.",
            ".##.....##....##",
            ".##....##.....##",
            "..##...##....##.",
            "...##.##....##..",
            "......##........",
            "................",
            "................",
            "................",
            "................"};
    private static final String[] SHIELD = {
            "................",
            "................",
            "................",
            "...##########...",
            "...##########...",
            "...########.##..",
            "...#######..##..",
            "...#..###..###..",
            "...##..#..####..",
            "....##...####...",
            ".....##.####....",
            "......#####.....",
            ".......###......",
            "................",
            "................",
            "................"};
    private static final String[] STAR = {
            "................",
            "................",
            "................",
            ".......##.......",
            ".......##.......",
            "......####......",
            "..############..",
            "...##########...",
            "....########....",
            ".....######.....",
            "....########....",
            "....###..###....",
            "...##......##...",
            "................",
            "................",
            "................"};

    private RoleBadge() {
    }

    /** Cor do selo de um cargo. */
    public static int color(Role role) {
        switch (role) {
            case DONO:
                return 0xFFF2A93B;
            case DESENVOLVEDOR:
                return 0xFF23B5D3;
            case MODERADOR:
                return 0xFF5571F2;
            default:
                return 0xFF3DBE7C;
        }
    }

    private static String[] glyph(Role role) {
        switch (role) {
            case DONO:
                return CROWN;
            case DESENVOLVEDOR:
                return CODE;
            case MODERADOR:
                return SHIELD;
            default:
                return STAR;
        }
    }

    /** O que há em uma célula do desenho 16x16. */
    public static int cell(Role role, int column, int row) {
        int nearX = Math.min(column, CELLS - 1 - column);
        int nearY = Math.min(row, CELLS - 1 - row);
        if (nearX < CORNER && nearY < CORNER) {
            double dx = CORNER - nearX - 0.5;
            double dy = CORNER - nearY - 0.5;
            if (dx * dx + dy * dy > CORNER * CORNER) {
                return EMPTY;
            }
        }
        if (glyph(role)[row].charAt(column) == '#') {
            return GLYPH;
        }
        return row < CELLS / 2 ? TOP : BOTTOM;
    }

    /** Ocupa {@link #SIZE} unidades a partir de (x, y). */
    public static void draw(Role role, int x, int y) {
        int base = color(role);
        int shade = 0xFF000000 | ((base >> 16 & 0xFF) * 4 / 5) << 16 | ((base >> 8 & 0xFF) * 4 / 5) << 8
                | (base & 0xFF) * 4 / 5;
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 0);
        GlStateManager.scale(0.5F, 0.5F, 1);
        for (int row = 0; row < CELLS; row++) {
            int start = 0;
            for (int column = 1; column <= CELLS; column++) {
                // Células iguais seguidas viram um retângulo só.
                if (column == CELLS || cell(role, column, row) != cell(role, start, row)) {
                    int kind = cell(role, start, row);
                    if (kind != EMPTY) {
                        RenderUtils.rect(start, row, column - start, 1,
                                kind == GLYPH ? WHITE : kind == TOP ? base : shade);
                    }
                    start = column;
                }
            }
        }
        GlStateManager.popMatrix();
        GlStateManager.color(1, 1, 1, 1);
    }
}
