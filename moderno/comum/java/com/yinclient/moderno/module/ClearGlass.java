package com.yinclient.moderno.module;

import com.yinclient.moderno.core.Hooks;
import com.yinclient.moderno.core.Platform;
import com.yinclient.module.Category;
import com.yinclient.setting.BooleanSetting;

/** Deixa o vidro limpo, só com a moldura. Mudar o modo recarrega as texturas do jogo. */
final class ClearGlass extends YinModule {

    private final BooleanSetting stained = register(new BooleanSetting("Vidro colorido", true));
    private final Platform platform;
    private int requested = -1;

    ClearGlass(Platform platform) {
        super("Clear Glass", Category.VISUAL);
        this.platform = platform;
    }

    @Override
    public int glassMode() {
        return stained.get() ? 2 : 1;
    }

    private void sync(int wanted) {
        if (Hooks.glassApplied == wanted) {
            requested = -1;
        } else if (requested != wanted && platform.inWorld()) {
            requested = wanted;
            platform.runLater(platform::reloadTextures);
        }
    }

    @Override
    public void tick() {
        sync(glassMode());
    }

    @Override
    protected void disable() {
        sync(0);
    }
}
