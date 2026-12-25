package com.yinclient.moderno.module;

import com.yinclient.moderno.core.KeySetting;
import com.yinclient.moderno.core.Platform;
import com.yinclient.module.Category;
import com.yinclient.setting.StringSetting;

/** Entra em outra partida com uma tecla. */
final class QuickPlay extends YinModule {

    private final KeySetting key = register(new KeySetting("Tecla de jogar", KeySetting.NONE));
    private final StringSetting command = register(new StringSetting("Comando", "/play bedwars_eight_one", 100));
    private final KeyWatch edge = new KeyWatch();
    private final Platform platform;
    private long lastSent;

    QuickPlay(Platform platform) {
        super("QuickPlay", Category.UTILITY);
        this.platform = platform;
    }

    @Override
    public void tick() {
        long now = System.currentTimeMillis();
        if (key.get() != KeySetting.NONE && edge.pressed(platform, key.get()) && now - lastSent >= 2000
                && !command.get().trim().isEmpty()) {
            lastSent = now;
            platform.sendChat(command.get().trim());
        }
    }
}
