package com.yinclient.moderno.core;

/** Na 26.4 os efeitos de tela são uma lista por quadro: basta guardar o nível, e o mixin o acrescenta. */
public final class BlurSwitch {

    private static int level;

    private BlurSwitch() {
    }

    /** @param wanted 0 desliga; 1 a 3 são as intensidades. */
    public static void apply(int wanted) {
        level = wanted;
    }

    public static int level() {
        return level;
    }
}
