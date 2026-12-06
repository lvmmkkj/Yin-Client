package com.yinclient.moderno.module;

import com.yinclient.moderno.core.Platform;
import com.yinclient.module.Category;
import com.yinclient.setting.NumberSetting;

/** Reduz o tremor da câmera ao levar dano. */
final class HurtCam extends OptionModule {

    private final NumberSetting intensity = register(new NumberSetting("Intensidade (%)", 0, 0, 100, 10));

    HurtCam(Platform platform) {
        super("Hurt Cam", Category.PVP);
        option(() -> true, platform.damageTilt(chosen -> intensity.get() / 100.0));
    }
}
