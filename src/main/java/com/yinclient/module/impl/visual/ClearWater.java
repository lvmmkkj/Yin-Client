package com.yinclient.module.impl.visual;

import com.yinclient.module.Category;
import com.yinclient.module.Module;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.NumberSetting;

public class ClearWater extends Module {

    /** Densidade que corresponde a 100% de névoa, próxima da água original. */
    private static final float FULL_DENSITY = 0.1F;

    private final NumberSetting fog = register(new NumberSetting("Névoa (%)", 10, 0, 100, 5));
    private final BooleanSetting noOverlay = register(new BooleanSetting("Ocultar textura na tela", true));

    public ClearWater() {
        super("Clear Water", "Enxergue melhor debaixo d'água.", Category.VISUAL);
    }

    @Override
    protected float waterFogDensity(float density) {
        return FULL_DENSITY * fog.getFloat() / 100.0F;
    }

    @Override
    protected boolean hidesWaterOverlay() {
        return noOverlay.get();
    }
}
