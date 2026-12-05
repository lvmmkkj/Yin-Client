package com.yinclient.moderno.module;

import com.yinclient.moderno.core.GameKey;
import com.yinclient.moderno.core.Platform;
import com.yinclient.module.hud.ClickTracker;

/** Cliques por segundo, contados pela passagem de solto para pressionado. */
final class Cps {

    private final ClickTracker tracker = new ClickTracker();
    private boolean wasDown;

    void sample(Platform platform, GameKey key) {
        boolean down = platform.keyDown(key);
        if (down && !wasDown) {
            tracker.click();
        }
        wasDown = down;
    }

    int perSecond() {
        return tracker.perSecond();
    }
}
