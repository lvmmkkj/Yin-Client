package com.yinclient.moderno.module;

import com.yinclient.moderno.core.Platform;
import com.yinclient.module.Category;

/** Troca a fonte do jogo pela do Yin; desligado, volta a fonte do Minecraft. */
public final class CustomFont extends YinModule {

    private final Platform platform;

    CustomFont(Platform platform) {
        super("Custom Font", Category.VISUAL);
        this.platform = platform;
        setEnabled(true);
    }

    /** Chamado todo tick, ligado ou não: aplica a escolha quando o jogo pode recarregar os recursos. */
    public void sync() {
        com.yinclient.moderno.core.Hooks.smoothFont = isEnabled();
        platform.customFont(isEnabled());
    }
}
