package com.yinclient.moderno.module;

import com.yinclient.moderno.core.Platform;
import com.yinclient.module.Category;
import com.yinclient.setting.NumberSetting;

/** Descarta as partículas que passarem do limite na tela. */
final class ParticleLimiter extends YinModule {

    private final NumberSetting limit = register(new NumberSetting("Máximo", 500, 0, 4000, 100));
    private final Platform platform;
    /** Contagem do último tick, somada às que entraram depois. */
    private int visible;

    ParticleLimiter(Platform platform) {
        super("Particle Limiter", Category.PERFORMANCE);
        this.platform = platform;
    }

    @Override
    public void tick() {
        visible = platform.world() == null ? 0 : platform.particles();
    }

    @Override
    public boolean allowsParticle() {
        if (visible >= limit.get()) {
            return false;
        }
        visible++;
        return true;
    }
}
