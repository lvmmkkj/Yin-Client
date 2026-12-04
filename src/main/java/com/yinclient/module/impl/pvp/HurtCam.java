package com.yinclient.module.impl.pvp;

import com.yinclient.module.Category;
import com.yinclient.module.Module;
import com.yinclient.setting.NumberSetting;

public class HurtCam extends Module {

    private final NumberSetting intensity = register(new NumberSetting("Intensidade (%)", 0, 0, 100, 10));

    public HurtCam() {
        super("Hurt Cam", "Reduz o tremor da câmera ao levar dano.", Category.PVP);
    }

    @Override
    protected float modifyHurtShake(float degrees) {
        return degrees * intensity.getFloat() / 100.0F;
    }
}
