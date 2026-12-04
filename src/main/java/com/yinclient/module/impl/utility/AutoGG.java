package com.yinclient.module.impl.utility;

import com.yinclient.module.Category;
import com.yinclient.module.Module;
import com.yinclient.setting.NumberSetting;
import com.yinclient.setting.StringSetting;
import net.minecraft.client.Minecraft;

/** Envia uma mensagem no chat quando o servidor anuncia o fim da partida. */
public class AutoGG extends Module {

    /** Evita repetir a mensagem quando o placar final tem várias linhas. */
    private static final long COOLDOWN_MILLIS = 30000;

    private final StringSetting message = register(new StringSetting("Mensagem", "gg", 100));
    private final NumberSetting delay = register(new NumberSetting("Atraso (s)", 1, 0, 5, 0.5));
    private final StringSetting triggers = register(new StringSetting("Gatilhos (;)",
            "winner;1st killer;game over;vencedor;fim de jogo", 200));
    private long sendAt;
    private long lastTrigger;

    public AutoGG() {
        super("AutoGG", "Manda gg no fim da partida.", Category.UTILITY);
    }

    @Override
    protected void onChat(String line) {
        long now = System.currentTimeMillis();
        if (now - lastTrigger >= COOLDOWN_MILLIS && EndOfGame.matches(line, triggers.get())) {
            lastTrigger = now;
            sendAt = now + (long) (delay.get() * 1000);
        }
    }

    @Override
    protected void onTick() {
        if (sendAt == 0 || System.currentTimeMillis() < sendAt) {
            return;
        }
        sendAt = 0;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer != null && !message.get().trim().isEmpty()) {
            mc.thePlayer.sendChatMessage(message.get().trim());
        }
    }

    @Override
    protected void onDisable() {
        sendAt = 0;
    }
}
