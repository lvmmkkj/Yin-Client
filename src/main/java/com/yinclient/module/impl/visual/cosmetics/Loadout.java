package com.yinclient.module.impl.visual.cosmetics;

/** Cosméticos escolhidos, com índices e tamanho sempre dentro dos limites. */
public final class Loadout {

    /** Os dois jeitos de desenhar um item; as capas são tecido e têm um só. */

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
        int chosen = index >= 0 && index < slot.count() ? index : 0;
        pixels[slot.ordinal()] = slot.pixel(chosen);
        items[slot.ordinal()] = slot.drawn(chosen);
        colors[slot.ordinal()] = color;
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

    /** Até onde vai, em z, o item das costas; a capa passa por cima dele. Zero sem item atrás. */
    float backDepth() {
        // Na ordem dos itens do corpo; cachecol, gravata e cauda não afastam a capa.
        float[] plain = {0, 6.4F, 3.9F, 4.7F, 0, 0, 0, 5.5F, 3.8F, 4.6F, 4.2F, 4.3F};
        float[] blocks = {0, 6.4F, 3.5F, 2.9F, 0, 0, 0};
        int item = items[Slot.BODY.ordinal()];
        float[] depths = pixels[Slot.BODY.ordinal()] ? blocks : plain;
        float depth = item < depths.length ? depths[item] : 0;
        return depth == 0 ? 0 : 2 + (depth - 2) * bodySize / 100.0F;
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
