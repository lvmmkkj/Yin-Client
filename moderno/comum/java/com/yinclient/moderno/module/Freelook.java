package com.yinclient.moderno.module;

import com.yinclient.moderno.core.Gameplay.Hotkey;
import com.yinclient.moderno.core.Platform;
import com.yinclient.module.Category;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.ModeSetting;

/** Olha ao redor sem virar o jogador. Alguns servidores proíbem. */
final class Freelook extends YinModule {

    private static final String HOLD = "Segurar";
    private static final String TOGGLE = "Alternar";
    /** Graus por unidade de movimento do mouse, como o próprio jogo usa. */
    private static final float TURN = 0.15F;

    private final ModeSetting key = register(
            new ModeSetting("Tecla", Hotkey.LEFT_ALT.label(), Hotkey.labels()));
    private final ModeSetting mode = register(new ModeSetting("Modo", HOLD, HOLD, TOGGLE));
    private final BooleanSetting invert = register(new BooleanSetting("Inverter vertical", false));

    private final Platform platform;
    private final float[] angles = new float[2];
    private Runnable restore;
    private boolean toggled;
    private boolean wasDown;

    Freelook(Platform platform) {
        super("Freelook", Category.VISUAL);
        this.platform = platform;
    }

    @Override
    public void tick() {
        boolean down = platform.inWorld() && !platform.screenOpen() && platform.hotkeyDown(Hotkey.of(key.get()));
        if (TOGGLE.equals(mode.get())) {
            if (down && !wasDown) {
                toggled = !toggled;
            }
        } else {
            toggled = false;
        }
        wasDown = down;
        boolean wanted = TOGGLE.equals(mode.get()) ? toggled && platform.inWorld() && !platform.screenOpen() : down;
        if (wanted && restore == null) {
            angles[0] = platform.yaw();
            angles[1] = platform.pitch();
            restore = platform.thirdPerson();
        } else if (!wanted) {
            stop();
        }
    }

    @Override
    public boolean turn(double x, double y) {
        if (restore == null) {
            return false;
        }
        angles[0] += (float) x * TURN;
        float pitch = angles[1] + (float) (invert.get() ? -y : y) * TURN;
        angles[1] = Math.max(-90.0F, Math.min(90.0F, pitch));
        return true;
    }

    @Override
    public float[] cameraAngles() {
        return restore == null ? null : angles;
    }

    private void stop() {
        if (restore != null) {
            restore.run();
            restore = null;
        }
    }

    @Override
    protected void disable() {
        toggled = false;
        stop();
    }

    @Override
    public void shutdown() {
        stop();
    }
}
