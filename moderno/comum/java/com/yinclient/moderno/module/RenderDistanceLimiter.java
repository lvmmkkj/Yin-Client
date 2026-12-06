package com.yinclient.moderno.module;

import com.yinclient.moderno.core.Platform;
import com.yinclient.module.Category;
import com.yinclient.setting.NumberSetting;

/** Limita a visão e a simulação sem mexer nas opções gravadas do jogo. */
final class RenderDistanceLimiter extends OptionModule {

    private final NumberSetting view = register(new NumberSetting("Visão (pedaços)", 12, 2, 32, 1));
    private final NumberSetting simulation = register(new NumberSetting("Simulação (pedaços)", 8, 5, 32, 1));

    RenderDistanceLimiter(Platform platform) {
        super("Render Distance", Category.PERFORMANCE);
        option(() -> true, platform.renderDistance(chosen -> Math.min(chosen, view.get().intValue())));
        option(() -> true, platform.simulationDistance(chosen -> Math.min(chosen, simulation.get().intValue())));
    }
}
