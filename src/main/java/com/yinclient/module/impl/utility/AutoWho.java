package com.yinclient.module.impl.utility;

import com.yinclient.module.Category;
import com.yinclient.module.Module;
import com.yinclient.setting.StringSetting;
import net.minecraft.client.Minecraft;

/** Manda "/who" quando o servidor anuncia o começo da partida. */
public class AutoWho extends Module {

    private final StringSetting triggers = register(new StringSetting("Gatilhos (;)",
            "cages opened;protect your bed;a partida começou", 200));
    private long lastSent;

    public AutoWho() {
        super("AutoWho", "Manda /who no começo da partida.", Category.UTILITY);
    }

    @Override
    protected void onChat(String line) {
        Minecraft mc = Minecraft.getMinecraft();
        long now = System.currentTimeMillis();
        if (mc.thePlayer != null && now - lastSent >= 30000 && EndOfGame.matches(line, triggers.get())) {
            lastSent = now;
            mc.thePlayer.sendChatMessage("/who");
        }
    }
}
