package com.yinclient.moderno.module;

import com.yinclient.moderno.core.Platform;
import com.yinclient.module.Category;
import com.yinclient.setting.NumberSetting;

/** Ilumina áreas escuras sem mexer no brilho gravado nas opções. */
final class Fullbright extends OptionModule {

    private final NumberSetting gamma = register(new NumberSetting("Gamma", 10.0, 2.0, 15.0, 0.5));

    Fullbright(Platform platform) {
        super("Fullbright", Category.VISUAL);
        option(() -> true, platform.gamma(chosen -> gamma.get()));
    }
}
