package com.yinclient.moderno.ui;

import com.yinclient.moderno.core.Platform;
import com.yinclient.ui.MenuScale;

/** Escala das telas do client nas versões novas, a mesma da tela inicial. */
final class Scale {

    private Scale() {
    }

    /** Unidades do menu por unidade da interface do jogo. */
    static float factor(Platform platform) {
        int gameScale = Math.max(1, Math.round(platform.guiScale()));
        return MenuScale.of(gameScale, platform.windowHeight()) / (float) gameScale;
    }
}
