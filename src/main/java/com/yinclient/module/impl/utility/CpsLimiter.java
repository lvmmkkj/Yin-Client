package com.yinclient.module.impl.utility;

import com.yinclient.module.Category;
import com.yinclient.module.Module;
import com.yinclient.setting.NumberSetting;

/** Ignora cliques acima do limite, para não passar do que o servidor permite. */
public class CpsLimiter extends Module {

    private static CpsLimiter instance;

    private final NumberSetting limit = register(new NumberSetting("Cliques por segundo", 16, 5, 30, 1));
    private final long[] last = new long[2];

    public CpsLimiter() {
        super("CPS Limiter", "Ignora cliques acima do limite.", Category.UTILITY);
        instance = this;
    }

    /** @param button 0 para o esquerdo, 1 para o direito. */
    public static boolean allow(int button) {
        if (instance == null || !instance.isEnabled()) {
            return true;
        }
        long now = System.nanoTime();
        if (now - instance.last[button] < 1000000000L / (long) instance.limit.getFloat()) {
            return false;
        }
        instance.last[button] = now;
        return true;
    }
}
