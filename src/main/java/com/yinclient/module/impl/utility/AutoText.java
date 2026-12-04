package com.yinclient.module.impl.utility;

import com.yinclient.module.Category;
import com.yinclient.module.Module;
import com.yinclient.setting.KeybindSetting;
import com.yinclient.setting.StringSetting;
import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.List;

/** Envia mensagens ou comandos prontos por atalho. */
public class AutoText extends Module {

    private static final int SLOTS = 5;
    /** Intervalo mínimo entre envios, para não ser tratado como spam. */
    private static final long INTERVAL_MILLIS = 1000;

    private final List<StringSetting> messages = new ArrayList<StringSetting>();
    private final List<KeybindSetting> keys = new ArrayList<KeybindSetting>();
    private long lastSent;

    public AutoText() {
        super("AutoText", "Envia mensagens e comandos prontos por atalho.", Category.UTILITY);
        for (int i = 1; i <= SLOTS; i++) {
            messages.add(register(new StringSetting("Mensagem " + i, "", 100)));
            keys.add(register(new KeybindSetting("Tecla " + i, KeybindSetting.NONE)));
        }
    }

    @Override
    protected void onKeyDown(int code) {
        for (int i = 0; i < SLOTS; i++) {
            String message = messages.get(i).get().trim();
            if (code > 0 && keys.get(i).get() == code && !message.isEmpty()) {
                send(message);
                return;
            }
        }
    }

    private void send(String message) {
        Minecraft mc = Minecraft.getMinecraft();
        long now = System.currentTimeMillis();
        if (mc.thePlayer != null && now - lastSent >= INTERVAL_MILLIS) {
            lastSent = now;
            mc.thePlayer.sendChatMessage(message);
        }
    }
}
