package com.yinclient.moderno.module;

import com.yinclient.moderno.core.Gameplay.Hotkey;
import com.yinclient.moderno.core.Platform;
import com.yinclient.module.Category;
import com.yinclient.module.impl.visual.ZoomLevel;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.ModeSetting;
import com.yinclient.setting.NumberSetting;

/** Aproxima a visão enquanto a tecla de zoom estiver pressionada. */
final class Zoom extends YinModule {

    private final ModeSetting key = register(new ModeSetting("Tecla", Hotkey.C.label(), Hotkey.labels()));
    private final NumberSetting factor = register(new NumberSetting("Aproximação", 4.0, 1.5, 10.0, 0.5));
    private final BooleanSetting smooth = register(new BooleanSetting("Câmera suave", true));
    private final BooleanSetting wheel = register(new BooleanSetting("Roda do mouse ajusta", true));
    private final BooleanSetting animated = register(new BooleanSetting("Transição suave", true));

    private final Platform platform;
    private final ZoomLevel level = new ZoomLevel();
    private boolean smoothApplied;
    private boolean previousSmooth;

    Zoom(Platform platform) {
        super("Zoom", Category.VISUAL);
        this.platform = platform;
    }

    private boolean holding() {
        return platform.inWorld() && !platform.screenOpen() && platform.hotkeyDown(Hotkey.of(key.get()));
    }

    @Override
    public float fovDivisor() {
        boolean holding = holding();
        applySmoothCamera(holding && smooth.get());
        return level.update(holding, factor.getFloat(), animated.get(), System.nanoTime());
    }

    @Override
    public boolean scroll(int direction) {
        if (!wheel.get() || !holding()) {
            return false;
        }
        level.scroll(direction, factor.getFloat());
        return true;
    }

    @Override
    public void tick() {
        if (!holding()) {
            applySmoothCamera(false);
        }
    }

    @Override
    protected void disable() {
        level.reset();
        applySmoothCamera(false);
    }

    @Override
    public void shutdown() {
        applySmoothCamera(false);
    }

    /** Guarda a preferência do jogador ao aproximar e a devolve ao soltar. */
    private void applySmoothCamera(boolean wanted) {
        if (wanted == smoothApplied) {
            return;
        }
        if (wanted) {
            previousSmooth = platform.smoothCamera();
            platform.smoothCamera(true);
        } else {
            platform.smoothCamera(previousSmooth);
        }
        smoothApplied = wanted;
    }
}
