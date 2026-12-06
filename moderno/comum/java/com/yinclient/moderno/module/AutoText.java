package com.yinclient.moderno.module;

import com.yinclient.moderno.core.KeySetting;
import com.yinclient.moderno.core.Platform;
import com.yinclient.module.Category;
import com.yinclient.setting.StringSetting;

import java.util.ArrayList;
import java.util.List;

/** Envia mensagens e comandos prontos por atalho. */
final class AutoText extends YinModule {

    private static final int SLOTS = 5;
    /** Intervalo mínimo entre envios, para não ser tratado como spam. */
    private static final long INTERVAL_MILLIS = 1000;

    private final List<StringSetting> messages = new ArrayList<>();
    private final List<KeySetting> keys = new ArrayList<>();
    private final List<KeyWatch> watches = new ArrayList<>();
    private final Platform platform;
    private long lastSent;

    AutoText(Platform platform) {
        super("AutoText", Category.UTILITY);
        this.platform = platform;
        for (int i = 1; i <= SLOTS; i++) {
            messages.add(register(new StringSetting("Mensagem " + i, "", 100)));
            keys.add(register(new KeySetting("Tecla " + i, KeySetting.NONE)));
            watches.add(new KeyWatch());
        }
    }

    @Override
    public void tick() {
        for (int i = 0; i < SLOTS; i++) {
            if (watches.get(i).pressed(platform, keys.get(i).get())) {
                send(messages.get(i).get().trim());
            }
        }
    }

    private void send(String message) {
        long now = System.currentTimeMillis();
        if (!message.isEmpty() && now - lastSent >= INTERVAL_MILLIS) {
            lastSent = now;
            platform.sendChat(message);
        }
    }
}
