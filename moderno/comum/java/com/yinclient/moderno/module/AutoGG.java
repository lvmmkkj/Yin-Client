package com.yinclient.moderno.module;

import com.yinclient.moderno.core.Platform;
import com.yinclient.module.Category;
import com.yinclient.module.impl.utility.EndOfGame;
import com.yinclient.setting.NumberSetting;
import com.yinclient.setting.StringSetting;

/** Manda a mensagem escolhida quando o servidor anuncia o fim da partida. */
final class AutoGG extends YinModule {

    /** Evita repetir a mensagem quando o placar final tem várias linhas. */
    private static final long COOLDOWN_MILLIS = 30000;

    private final StringSetting message = register(new StringSetting("Mensagem", "gg", 100));
    private final NumberSetting delay = register(new NumberSetting("Atraso (s)", 1, 0, 5, 0.5));
    private final StringSetting triggers = register(new StringSetting("Gatilhos (;)",
            "winner;1st killer;game over;vencedor;fim de jogo", 200));

    private final Platform platform;
    private long sendAt;
    private long lastTrigger;

    AutoGG(Platform platform) {
        super("AutoGG", Category.UTILITY);
        this.platform = platform;
    }

    @Override
    public void chat(String line) {
        long now = System.currentTimeMillis();
        if (now - lastTrigger >= COOLDOWN_MILLIS && EndOfGame.matches(line, triggers.get())) {
            lastTrigger = now;
            sendAt = now + (long) (delay.get() * 1000);
        }
    }

    @Override
    public void tick() {
        if (sendAt == 0 || System.currentTimeMillis() < sendAt) {
            return;
        }
        sendAt = 0;
        if (platform.inWorld() && !message.get().trim().isEmpty()) {
            platform.sendChat(message.get().trim());
        }
    }

    @Override
    protected void disable() {
        sendAt = 0;
    }
}
