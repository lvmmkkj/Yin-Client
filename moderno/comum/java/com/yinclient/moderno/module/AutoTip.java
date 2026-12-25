package com.yinclient.moderno.module;

import com.yinclient.moderno.core.Platform;
import com.yinclient.module.Category;
import com.yinclient.module.impl.utility.HypixelAddress;
import com.yinclient.setting.NumberSetting;

/** Manda "/tip all" de tempos em tempos, só no Hypixel. */
final class AutoTip extends YinModule {

    private final NumberSetting minutes = register(new NumberSetting("Intervalo (min)", 15, 5, 60, 5));
    private final Platform platform;
    private long next;

    AutoTip(Platform platform) {
        super("AutoTip", Category.UTILITY);
        this.platform = platform;
    }

    @Override
    public void tick() {
        long now = System.currentTimeMillis();
        if (!platform.inWorld() || !HypixelAddress.matches(platform.serverAddress())) {
            next = 0;
        } else if (next == 0) {
            next = now + 10000;
        } else if (now >= next) {
            next = now + (long) (minutes.get() * 60000);
            platform.sendChat("/tip all");
        }
    }

    @Override
    protected void disable() {
        next = 0;
    }
}
