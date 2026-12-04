package com.yinclient.module.impl.pvp;

import com.yinclient.module.Category;
import com.yinclient.module.hud.TextHudModule;
import com.yinclient.setting.NumberSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;

public class ComboCounter extends TextHudModule {

    private static final int TICKS_PER_SECOND = 20;

    private final NumberSetting timeout = register(new NumberSetting("Zerar após (s)", 3, 1, 10, 1));
    private final ComboTracker tracker = new ComboTracker();
    /** Muda ao renascer ou trocar de mundo. */
    private Entity player;

    public ComboCounter() {
        super("Combo Counter", "Conta golpes seguidos sem levar dano.", Category.PVP, 50, 62, "Combo");
    }

    @Override
    protected void onAttack(Entity target) {
        if (target instanceof EntityLivingBase) {
            tracker.attack(target.getEntityId(), ((EntityLivingBase) target).hurtTime);
        }
    }

    @Override
    protected void onTick() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null || mc.theWorld == null) {
            return;
        }
        if (player != mc.thePlayer) {
            player = mc.thePlayer;
            tracker.reset();
        }
        int targetHurt = -1;
        if (tracker.getPendingTarget() >= 0) {
            Entity target = mc.theWorld.getEntityByID(tracker.getPendingTarget());
            if (target instanceof EntityLivingBase) {
                targetHurt = ((EntityLivingBase) target).hurtTime;
            }
        }
        tracker.tick(mc.thePlayer.hurtTime, targetHurt, timeout.get().intValue() * TICKS_PER_SECOND);
    }

    @Override
    protected void onDisable() {
        tracker.reset();
    }

    @Override
    protected String value() {
        return Integer.toString(tracker.getCombo());
    }

    @Override
    protected String widestValue() {
        return "000";
    }

    @Override
    protected String standard(String label, String value) {
        return label + ": " + value;
    }
}
