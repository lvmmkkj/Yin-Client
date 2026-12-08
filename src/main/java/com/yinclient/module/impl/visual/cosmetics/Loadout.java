package com.yinclient.module.impl.visual.cosmetics;

/** Cosméticos escolhidos, com índices e tamanho sempre dentro dos limites. */
public final class Loadout {

    /** Os dois jeitos de desenhar um item; as capas são tecido e têm um só. */
    public static final String REAL = "Realista";
    public static final String PIXEL = "Pixel";

    static final int MIN_WINGS = 60;
    static final int MAX_WINGS = 160;

    private final int[] items = new int[Slot.values().length];
    private final int[] colors = new int[Slot.values().length];
    private final boolean[] pixels = new boolean[Slot.values().length];
    /** Segunda cor, usada pelos desenhos das capas. */
    int capeDetail = 0xFFF2F3F7;
    int wingSize = 100;
    /** Ajustes finos, em porcentagem do normal. */
    int capeFlow = 100;
    int wingFlap = 100;
    int wingSpread = 100;
    int headSize = 100;
    int bodySize = 100;
    int auraSize = 100;
    int auraSpeed = 100;
    /** Deslocamento para cima, em pixels do modelo. */
    float headLift;
    float faceLift;
    /** Textura da imagem do usuário, ou -1 para o desenho do client. */
    int capeTexture = -1;

    public Loadout() {
        for (int i = 0; i < colors.length; i++) {
            colors[i] = 0xFFFFFFFF;
        }
    }

    public Loadout wear(Slot slot, int index, int color) {
        items[slot.ordinal()] = index >= 0 && index < slot.count() ? index : 0;
        colors[slot.ordinal()] = color;
        return this;
    }

    /** Desenha o lugar em blocos, no estilo Pixel. */
    public Loadout style(Slot slot, String style) {
        pixels[slot.ordinal()] = PIXEL.equals(style);
        return this;
    }

    boolean pixel(Slot slot) {
        return pixels[slot.ordinal()];
    }

    Loadout wingSize(int percent) {
        wingSize = Math.max(MIN_WINGS, Math.min(MAX_WINGS, percent));
        return this;
    }

    Loadout capeDetail(int color) {
        capeDetail = color;
        return this;
    }

    public int item(Slot slot) {
        return items[slot.ordinal()];
    }

    public int color(Slot slot) {
        return colors[slot.ordinal()];
    }

    public boolean isEmpty() {
        for (int item : items) {
            if (item != 0) {
                return false;
            }
        }
        return true;
    }
}
