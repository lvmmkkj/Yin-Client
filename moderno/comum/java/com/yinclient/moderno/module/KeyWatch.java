package com.yinclient.moderno.module;

import com.yinclient.moderno.core.Platform;

/** Percebe o momento em que uma tecla é apertada, dentro do mundo e sem telas abertas. */
final class KeyWatch {

    private boolean down;

    boolean pressed(Platform platform, int code) {
        boolean now = platform.codeDown(code);
        boolean hit = now && !down && platform.inWorld() && !platform.screenOpen();
        down = now;
        return hit;
    }
}
