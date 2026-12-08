package com.yinclient.render;

/**
 * Ícones da barra lateral do menu, em 9x9 pontos, na cor do texto ao lado.
 * Sem nada do jogo, para servir ao client 1.8.9 e às versões novas.
 */
public enum SidebarIcon {

    ALL("####.####", "####.####", "####.####", "####.####", ".........",
            "####.####", "####.####", "####.####", "####.####"),
    PERFORMANCE(".....##..", "....##...", "...##....", "..#####..", ".#####...",
            "....##...", "...##....", "..##.....", "..#......"),
    PVP("......###", ".....####", "....####.", "#..####..", "##.###...",
            ".####....", "..##.....", ".####....", "##..##..."),
    VISUAL(".........", "..#####..", ".##...##.", "##.###.##", "#..###..#",
            "##.###.##", ".##...##.", "..#####..", "........."),
    UTILITY("..#...##.", ".##....##", ".###..###", ".########", "..######.",
            "...###...", "..###....", ".###.....", ".##......"),
    COSMETICS("..##.##..", ".###.###.", "#########", "##.###.##", "..#####..",
            "..#####..", "..#####..", "..#####..", "..#####.."),
    PROFILES("...###...", "..#####..", "..#####..", "...###...", ".........",
            "..#####..", ".#######.", "#########", "#########"),
    APPEARANCE("....#....", "....#....", "...###...", "..#####..", ".###.###.",
            ".##.####.", ".##.####.", ".#######.", "..#####..");

    /** Lado do ícone. */
    public static final int SIZE = 9;

    /** Quem desenha um retângulo cheio. */
    public interface Fill {
        void rect(int x, int y, int width, int height);
    }

    private final String[] rows;

    SidebarIcon(String... rows) {
        this.rows = rows;
    }

    /** Um retângulo por trecho seguido de cada linha. */
    public void draw(int x, int y, Fill fill) {
        for (int line = 0; line < rows.length; line++) {
            String row = rows[line];
            int start = -1;
            for (int column = 0; column <= row.length(); column++) {
                boolean on = column < row.length() && row.charAt(column) == '#';
                if (on && start < 0) {
                    start = column;
                } else if (!on && start >= 0) {
                    fill.rect(x + start, y + line, column - start, 1);
                    start = -1;
                }
            }
        }
    }
}
