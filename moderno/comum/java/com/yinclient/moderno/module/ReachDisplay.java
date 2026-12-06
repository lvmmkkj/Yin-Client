package com.yinclient.moderno.module;

import com.yinclient.moderno.core.Platform;
import com.yinclient.module.Category;
import com.yinclient.setting.NumberSetting;

import java.util.function.Supplier;

/** Mostra a distância do último golpe. */
final class ReachDisplay extends TextHud {

    private static final class Last {
        private double distance;
        private long at;
        private long hold = 4000;

        private String text() {
            return System.currentTimeMillis() - at > hold ? "-" : String.format("%.2f", distance);
        }
    }

    private final NumberSetting hold = register(new NumberSetting("Manter (s)", 4, 1, 10, 1));
    private final Platform platform;
    private final Last last;

    static ReachDisplay create(Platform platform) {
        Last last = new Last();
        return new ReachDisplay(platform, last, last::text);
    }

    private ReachDisplay(Platform platform, Last last, Supplier<String> value) {
        super("Reach Display", Category.PVP, 50, 70, "Alcance", "Alcance: 0,00", value,
                () -> "Alcance: " + value.get());
        this.platform = platform;
        this.last = last;
    }

    @Override
    public void attack(Object target) {
        double distance = platform.reachTo(target);
        if (distance >= 0) {
            last.distance = distance;
            last.hold = hold.get().longValue() * 1000;
            last.at = System.currentTimeMillis();
        }
    }

    @Override
    protected void disable() {
        last.at = 0;
    }
}
