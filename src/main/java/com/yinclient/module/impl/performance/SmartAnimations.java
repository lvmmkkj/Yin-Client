package com.yinclient.module.impl.performance;

import com.yinclient.module.Category;
import com.yinclient.module.Module;
import com.yinclient.setting.ModeSetting;

/**
 * Água, lava, fogo e portal trocam de quadro a cada tick, enviando imagens à placa de
 * vídeo. Atualizar menos vezes alivia computadores modestos.
 */
public class SmartAnimations extends Module {

    private static final String HALF = "Metade";
    private static final String QUARTER = "Um quarto";
    private static final String STOPPED = "Paradas";

    private final ModeSetting rate = register(new ModeSetting("Velocidade das texturas", HALF, HALF, QUARTER,
            STOPPED));
    private int tick;

    public SmartAnimations() {
        super("Smart Animations", "Atualiza menos a água, a lava e o fogo.", Category.PERFORMANCE);
    }

    @Override
    protected boolean allowTextureAnimation() {
        if (STOPPED.equals(rate.get())) {
            return false;
        }
        tick = (tick + 1) % 4;
        return QUARTER.equals(rate.get()) ? tick == 0 : tick % 2 == 0;
    }
}
