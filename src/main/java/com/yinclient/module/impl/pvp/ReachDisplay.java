package com.yinclient.module.impl.pvp;

import com.yinclient.module.Category;
import com.yinclient.module.hud.TextHudModule;
import com.yinclient.setting.NumberSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.util.MovingObjectPosition;

/** Distância do olho ao ponto atingido, medida no cliente no momento do golpe. */
public class ReachDisplay extends TextHudModule {

    private final NumberSetting hold = register(new NumberSetting("Manter (s)", 4, 1, 10, 1));
    private double distance;
    private long hitAt;

    public ReachDisplay() {
        super("Reach Display", "Mostra a distância do último golpe.", Category.PVP, 50, 70, "Alcance");
    }

    @Override
    protected void onAttack(Entity target) {
        Minecraft mc = Minecraft.getMinecraft();
        Entity viewer = mc.getRenderViewEntity();
        MovingObjectPosition aim = mc.objectMouseOver;
        if (viewer == null || aim == null || aim.entityHit != target || aim.hitVec == null) {
            return;
        }
        distance = viewer.getPositionEyes(1.0F).distanceTo(aim.hitVec);
        hitAt = System.currentTimeMillis();
    }

    @Override
    protected void onDisable() {
        hitAt = 0;
    }

    @Override
    protected String value() {
        if (System.currentTimeMillis() - hitAt > hold.get().longValue() * 1000) {
            return "-";
        }
        return String.format("%.2f", distance);
    }

    @Override
    protected String widestValue() {
        return "0,00";
    }

    @Override
    protected String standard(String label, String value) {
        return label + ": " + value;
    }
}
