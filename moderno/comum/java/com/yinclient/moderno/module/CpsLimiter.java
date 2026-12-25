package com.yinclient.moderno.module;

import com.yinclient.module.Category;
import com.yinclient.setting.NumberSetting;

/** Ignora cliques acima do limite. */
final class CpsLimiter extends YinModule {

    private final NumberSetting limit = register(new NumberSetting("Cliques por segundo", 16, 5, 30, 1));
    private final long[] last = new long[2];

    CpsLimiter() {
        super("CPS Limiter", Category.UTILITY);
    }

    @Override
    public boolean allowsClick(int button) {
        long now = System.nanoTime();
        if (now - last[button] < 1000000000L / (long) limit.getFloat()) {
            return false;
        }
        last[button] = now;
        return true;
    }
}
