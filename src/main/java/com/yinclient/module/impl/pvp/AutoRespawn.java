package com.yinclient.module.impl.pvp;

import com.yinclient.module.Category;
import com.yinclient.module.Module;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGameOver;

/** Sai da tela de morte sozinho; no hardcore a tela fica. */
public class AutoRespawn extends Module {

    private int waited;

    public AutoRespawn() {
        super("Auto Respawn", "Renasce sozinho ao morrer.", Category.PVP);
    }

    @Override
    protected void onTick() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null || mc.theWorld == null || !(mc.currentScreen instanceof GuiGameOver)
                || mc.theWorld.getWorldInfo().isHardcoreModeEnabled()) {
            waited = 0;
        } else if (++waited == 20) {
            mc.thePlayer.respawnPlayer();
            mc.displayGuiScreen(null);
        }
    }
}
