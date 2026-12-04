package com.yinclient.module.impl.visual.cosmetics;

/** Conjuntos prontos: um item e uma cor para cada lugar, na ordem de {@link Slot}. */
public enum Outfit {

    REALEZA("Realeza", new int[]{16, 0, 2, 0, 0, 6}, 0xFF8B2C4A, 0xFFECEEF4, 0xFFF5C84C, 0, 0, 0xFFF5C84C),
    ANJO("Anjo", new int[]{0, 1, 1, 0, 0, 6}, 0, 0xFFECEEF4, 0xFFFFE27A, 0, 0, 0xFFFFF3C4),
    DRAGAO("Dragão", new int[]{7, 2, 4, 4, 6, 5}, 0xFF3A1416, 0xFFB7322F, 0xFF2A2428, 0xFF23252E, 0xFFB7322F,
            0xFFF29A4B),
    CYBER("Cyber", new int[]{12, 7, 9, 3, 2, 7}, 0xFF16202E, 0xFF4CD3F0, 0xFF4CD3F0, 0xFF4CD3F0, 0xFF9AA4B8,
            0xFF4CD3F0),
    INVERNO("Inverno", new int[]{5, 8, 7, 0, 4, 3}, 0xFF2D4A7A, 0xFFBFE6FF, 0xFFD9434B, 0, 0xFFD9434B,
            0xFFFFFFFF),
    NATUREZA("Natureza", new int[]{8, 6, 12, 0, 1, 4}, 0xFF2F6B4A, 0xFFF29A4B, 0xFFF272B6, 0, 0xFF7A5C3A,
            0xFFF272B6);

    private final String title;
    private final int[] items;
    private final int[] colors;

    Outfit(String title, int[] items, int... colors) {
        this.title = title;
        this.items = items;
        this.colors = colors;
    }

    public String title() {
        return title;
    }

    public int item(Slot slot) {
        return items[slot.ordinal()];
    }

    /** Zero em um lugar sem item. */
    public int color(Slot slot) {
        return colors[slot.ordinal()];
    }
}
