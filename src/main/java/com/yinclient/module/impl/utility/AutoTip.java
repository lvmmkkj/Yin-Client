package com.yinclient.module.impl.utility;

import com.yinclient.module.Category;
import com.yinclient.module.Module;
import com.yinclient.setting.NumberSetting;
import net.minecraft.client.Minecraft;

/** Manda "/tip all" de tempos em tempos, só no Hypixel. */
public class AutoTip extends Module {

    private final NumberSetting minutes = register(new NumberSetting("Intervalo (min)", 15, 5, 60, 5));
    private long next;

    public AutoTip() {
        super("AutoTip", "Manda /tip all no Hypixel de tempos em tempos.", Category.UTILITY);
    }

    @Override
    protected void onTick() {
        Minecraft mc = Minecraft.getMinecraft();
        long now = System.currentTimeMillis();
        if (mc.thePlayer == null || mc.getCurrentServerData() == null
                || !HypixelAddress.matches(mc.getCurrentServerData().serverIP)) {
            next = 0;
        } else if (next == 0) {
            next = now + 10000;
        } else if (now >= next) {
            next = now + (long) (minutes.get() * 60000);
            mc.thePlayer.sendChatMessage("/tip all");
        }
    }

    @Override
    protected void onDisable() {
        next = 0;
    }
}
