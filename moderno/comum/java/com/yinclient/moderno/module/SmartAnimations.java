package com.yinclient.moderno.module;

import com.yinclient.module.Category;
import com.yinclient.setting.ModeSetting;

/** Água, lava, fogo e portal trocam de quadro a cada tick; atualizar menos vezes alivia computadores modestos. */
final class SmartAnimations extends YinModule {

    private static final String HALF = "Metade";
    private static final String QUARTER = "Um quarto";
    private static final String STOPPED = "Paradas";

    private final ModeSetting rate = register(new ModeSetting("Velocidade das texturas", HALF, HALF, QUARTER, STOPPED));
    private int ticks;

    SmartAnimations() {
        super("Smart Animations", Category.PERFORMANCE);
    }

    @Override
    public void tick() {
        ticks = (ticks + 1) & 0xFFFF;
    }

    @Override
    public boolean allowsTextureAnimation() {
        if (STOPPED.equals(rate.get())) {
            return false;
        }
        return ticks % (QUARTER.equals(rate.get()) ? 4 : 2) == 0;
    }
}
