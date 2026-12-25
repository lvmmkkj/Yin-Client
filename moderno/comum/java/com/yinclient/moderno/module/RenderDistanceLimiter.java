package com.yinclient.moderno.module;

import com.yinclient.moderno.core.Platform;
import com.yinclient.module.Category;
import com.yinclient.module.impl.performance.AdaptiveDistance;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.NumberSetting;

/** Limita a visão e a simulação sem mexer nas opções gravadas do jogo. */
final class RenderDistanceLimiter extends OptionModule {

    private final NumberSetting view = register(new NumberSetting("Visão (pedaços)", 12, 2, 32, 1));
    private final NumberSetting simulation = register(new NumberSetting("Simulação (pedaços)", 8, 5, 32, 1));
    private final BooleanSetting automatic = register(new BooleanSetting("Ajuste automático pelo FPS", false));
    private final NumberSetting target = register(new NumberSetting("FPS desejado", 90, 30, 240, 10));
    private final NumberSetting minimum = register(new NumberSetting("Mínimo (pedaços)", 6, 2, 16, 1));
    private final AdaptiveDistance distance = new AdaptiveDistance();
    private final Platform platform;
    private int chosen;
    private int ticks;

    RenderDistanceLimiter(Platform platform) {
        super("Render Distance Limiter", Category.PERFORMANCE);
        this.platform = platform;
        option(() -> true, platform.renderDistance(current -> Math.min(current,
                automatic.get() && chosen > 0 ? chosen : view.get().intValue())));
        option(() -> true, platform.simulationDistance(current -> Math.min(current, simulation.get().intValue())));
    }

    /** Uma medição por segundo, como no 1.8.9. */
    @Override
    public void tick() {
        super.tick();
        if (!automatic.get() || !platform.inWorld()) {
            distance.reset();
            chosen = 0;
            return;
        }
        if (++ticks >= 20) {
            ticks = 0;
            chosen = distance.update(platform.fps(), target.get().intValue(), minimum.get().intValue(),
                    view.get().intValue());
        }
    }
}
