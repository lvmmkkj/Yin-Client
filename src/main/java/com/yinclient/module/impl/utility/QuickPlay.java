package com.yinclient.module.impl.utility;

import com.yinclient.module.Category;
import com.yinclient.module.Module;
import com.yinclient.setting.KeybindSetting;
import com.yinclient.setting.StringSetting;
import net.minecraft.client.Minecraft;

/** Entra em outra partida com uma tecla. */
public class QuickPlay extends Module {

    private final KeybindSetting key = register(new KeybindSetting("Tecla de jogar", KeybindSetting.NONE));
    private final StringSetting command = register(new StringSetting("Comando", "/play bedwars_eight_one", 100));
    private long lastSent;

    public QuickPlay() {
        super("QuickPlay", "Entra em outra partida com uma tecla.", Category.UTILITY);
    }

    @Override
    protected void onKeyDown(int code) {
        Minecraft mc = Minecraft.getMinecraft();
        long now = System.currentTimeMillis();
        if (code != KeybindSetting.NONE && code == key.get() && mc.thePlayer != null && now - lastSent >= 2000
                && !command.get().trim().isEmpty()) {
            lastSent = now;
            mc.thePlayer.sendChatMessage(command.get().trim());
        }
    }
}
