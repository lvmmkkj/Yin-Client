package com.yinclient.module.impl.utility;

import com.yinclient.module.Category;
import com.yinclient.module.Module;
import com.yinclient.setting.NumberSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;

/**
 * Velocidade do voo, somente nos modos criativo e espectador. Voos liberados por um
 * servidor em outros modos ficam como o servidor definiu.
 */
public class FlightSpeed extends Module {

    private static final float VANILLA = 0.05F;
    private static final float LIMIT = 1.0F;

    private final NumberSetting speed = register(new NumberSetting("Velocidade (x)", 2.0, 0.5, 10.0, 0.5));
    private final NumberSetting boost = register(new NumberSetting("Impulso ao correr (x)", 1.0, 1.0, 3.0, 0.25));

    /** Jogador cuja velocidade foi alterada, para devolvê-la depois. */
    private EntityPlayerSP changed;
    private float previous = VANILLA;
    private float applied = -1;

    public FlightSpeed() {
        super("Flight Speed", "Ajusta a velocidade do voo no modo criativo e no espectador.", Category.UTILITY);
    }

    static float flySpeed(float multiplier, float boost, boolean sprinting) {
        return Math.min(LIMIT, VANILLA * multiplier * (sprinting ? boost : 1));
    }

    @Override
    protected void onTick() {
        EntityPlayerSP player = Minecraft.getMinecraft().thePlayer;
        if (player == null) {
            return;
        }
        if (!player.capabilities.isCreativeMode && !player.isSpectator()) {
            restore();
            return;
        }
        if (changed != player) {
            changed = player;
            // Um personagem recriado pode herdar o valor deste módulo, que não é o original.
            if (player.capabilities.getFlySpeed() != applied) {
                previous = player.capabilities.getFlySpeed();
            }
        }
        applied = flySpeed(speed.getFloat(), boost.getFloat(), player.isSprinting());
        player.capabilities.setFlySpeed(applied);
    }

    @Override
    protected void onDisable() {
        restore();
    }

    @Override
    protected void onShutdown() {
        restore();
    }

    private void restore() {
        if (changed != null) {
            changed.capabilities.setFlySpeed(previous);
            changed = null;
        }
    }
}
