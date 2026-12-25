package com.yinclient.moderno.module;

import com.yinclient.moderno.core.BlurSwitch;
import com.yinclient.module.Category;
import com.yinclient.setting.ModeSetting;

/** Deixa um rastro leve no movimento. */
final class MotionBlur extends YinModule {

    private final ModeSetting strength = register(new ModeSetting("Intensidade", "Média", "Leve", "Média", "Forte"));

    MotionBlur() {
        super("Motion Blur", Category.VISUAL);
    }

    @Override
    public void tick() {
        // A cada tique: trocar de câmera desfaz o efeito.
        BlurSwitch.apply("Leve".equals(strength.get()) ? 1 : "Forte".equals(strength.get()) ? 3 : 2);
    }

    @Override
    protected void disable() {
        BlurSwitch.apply(0);
    }
}
