package com.yinclient.module.impl.visual;

import com.yinclient.module.Category;
import com.yinclient.module.Module;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.util.MovingObjectPosition;

/** Animação do 1.7: a mão balança enquanto bloqueia, come ou puxa o arco. Só visual, nada vai ao servidor. */
public class OldAnimations extends Module {

    private static boolean active;

    public OldAnimations() {
        super("Old Animations", "Balanço da mão do 1.7 ao bloquear, comer ou mirar.", Category.VISUAL);
    }

    public static boolean active() {
        return active;
    }

    @Override
    protected void onEnable() {
        active = true;
    }

    @Override
    protected void onDisable() {
        active = false;
    }

    @Override
    protected void onTick() {
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayerSP player = mc.thePlayer;
        if (player == null || !player.isUsingItem() || !mc.gameSettings.keyBindAttack.isKeyDown()
                || mc.objectMouseOver == null
                || mc.objectMouseOver.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK) {
            return;
        }
        // Sem swingItem(): ele avisaria o servidor.
        if (!player.isSwingInProgress || player.swingProgressInt >= 3) {
            player.swingProgressInt = -1;
            player.isSwingInProgress = true;
        }
    }
}
