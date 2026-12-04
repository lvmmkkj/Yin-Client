package com.yinclient.module.impl.visual;

import com.yinclient.module.Category;
import com.yinclient.module.Module;
import com.yinclient.setting.ModeSetting;

/** Troca o clima apenas na tela do jogador. Em biomas frios, a chuva aparece como neve. */
public class WeatherChanger extends Module {

    private static final String CLEAR = "Limpo";
    private static final String STORM = "Tempestade";

    private final ModeSetting weather = register(new ModeSetting("Clima", CLEAR, CLEAR, "Chuva", STORM));

    public WeatherChanger() {
        super("Weather Changer", "Troca o clima na sua tela.", Category.VISUAL);
    }

    @Override
    protected float modifyRainStrength(float strength) {
        return CLEAR.equals(weather.get()) ? 0 : 1;
    }

    @Override
    protected float modifyThunderStrength(float strength) {
        return STORM.equals(weather.get()) ? 1 : 0;
    }
}
