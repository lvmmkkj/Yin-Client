package com.yinclient.moderno.module;

import com.yinclient.module.Category;
import com.yinclient.setting.ModeSetting;

/** Troca o clima apenas na tela do jogador. Em biomas frios, a chuva aparece como neve. */
final class WeatherChanger extends YinModule {

    private static final String CLEAR = "Limpo";
    private static final String STORM = "Tempestade";

    private final ModeSetting weather = register(new ModeSetting("Clima", CLEAR, CLEAR, "Chuva", STORM));

    WeatherChanger() {
        super("Weather Changer", Category.VISUAL);
    }

    @Override
    public float rain(float strength) {
        return CLEAR.equals(weather.get()) ? 0 : 1;
    }

    @Override
    public float thunder(float strength) {
        return STORM.equals(weather.get()) ? 1 : 0;
    }
}
