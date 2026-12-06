package com.yinclient.moderno.module;

import com.yinclient.moderno.core.Platform;
import com.yinclient.module.Category;
import com.yinclient.setting.NumberSetting;

/** Velocidade do voo, somente no criativo e no espectador. */
final class FlightSpeed extends YinModule {

    private static final float VANILLA = 0.05F;
    private static final float LIMIT = 1.0F;

    private final NumberSetting speed = register(new NumberSetting("Velocidade (x)", 2.0, 0.5, 10.0, 0.5));
    private final NumberSetting boost = register(new NumberSetting("Impulso ao correr (x)", 1.0, 1.0, 3.0, 0.25));
    private final Platform platform;
    private boolean changed;
    private float previous = VANILLA;
    private float applied = -1;

    FlightSpeed(Platform platform) {
        super("Flight Speed", Category.UTILITY);
        this.platform = platform;
    }

    static float flySpeed(float multiplier, float boost, boolean sprinting) {
        return Math.min(LIMIT, VANILLA * multiplier * (sprinting ? boost : 1));
    }

    @Override
    public void tick() {
        if (!platform.inWorld()) {
            changed = false;
            return;
        }
        float current = platform.flySpeed();
        if (current < 0) {
            restore();
            return;
        }
        if (!changed) {
            changed = true;
            // Um personagem recriado pode herdar o valor deste módulo, que não é o original.
            if (current != applied) {
                previous = current;
            }
        }
        applied = flySpeed((float) speed.get().doubleValue(), (float) boost.get().doubleValue(), platform.sprinting());
        platform.flySpeed(applied);
    }

    private void restore() {
        if (changed) {
            changed = false;
            if (platform.inWorld() && platform.flySpeed() >= 0) {
                platform.flySpeed(previous);
            }
        }
    }

    @Override
    protected void disable() {
        restore();
    }

    @Override
    public void shutdown() {
        restore();
    }
}
