package com.yinclient.moderno.module;

import com.yinclient.moderno.core.Platform;
import com.yinclient.module.Category;
import com.yinclient.module.impl.utility.EndOfGame;
import com.yinclient.setting.StringSetting;

/** Manda "/who" quando o servidor anuncia o começo da partida. */
final class AutoWho extends YinModule {

    private final StringSetting triggers = register(new StringSetting("Gatilhos (;)",
            "cages opened;protect your bed;a partida começou", 200));
    private final Platform platform;
    private long lastSent;

    AutoWho(Platform platform) {
        super("AutoWho", Category.UTILITY);
        this.platform = platform;
    }

    @Override
    public void chat(String line) {
        long now = System.currentTimeMillis();
        if (platform.inWorld() && now - lastSent >= 30000 && EndOfGame.matches(line, triggers.get())) {
            lastSent = now;
            platform.sendChat("/who");
        }
    }
}
