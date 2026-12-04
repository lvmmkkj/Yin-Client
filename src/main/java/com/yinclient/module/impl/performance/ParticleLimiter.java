package com.yinclient.module.impl.performance;

import com.yinclient.module.Category;
import com.yinclient.module.Module;
import com.yinclient.setting.NumberSetting;

public class ParticleLimiter extends Module {

    private final NumberSetting limit = register(new NumberSetting("Máximo", 500, 0, 4000, 100));

    public ParticleLimiter() {
        super("Particle Limiter", "Limita as partículas na tela.", Category.PERFORMANCE);
    }

    @Override
    protected boolean allowParticle(int visible) {
        return visible < limit.get().intValue();
    }
}
