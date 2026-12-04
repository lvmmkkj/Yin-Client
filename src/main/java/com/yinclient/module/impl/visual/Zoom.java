package com.yinclient.module.impl.visual;

import com.yinclient.module.Category;
import com.yinclient.module.Module;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.KeybindSetting;
import com.yinclient.setting.NumberSetting;
import net.minecraft.client.Minecraft;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.Display;

/** Aproxima a visão enquanto a tecla de zoom estiver pressionada; a roda do mouse ajusta. */
public class Zoom extends Module {

    private final KeybindSetting holdKey = register(new KeybindSetting("Tecla de zoom", Keyboard.KEY_C));
    private final NumberSetting factor = register(new NumberSetting("Aproximação", 4.0, 1.5, 10.0, 0.5));
    private final BooleanSetting smooth = register(new BooleanSetting("Câmera suave", true));
    private final BooleanSetting wheel = register(new BooleanSetting("Roda do mouse ajusta", true));
    private final BooleanSetting animated = register(new BooleanSetting("Transição suave", true));

    private final ZoomLevel level = new ZoomLevel();
    private boolean smoothApplied;
    private boolean previousSmooth;

    public Zoom() {
        super("Zoom", "Aproxima a visão enquanto a tecla de zoom estiver pressionada.", Category.VISUAL);
    }

    private boolean holding() {
        Minecraft mc = Minecraft.getMinecraft();
        int key = holdKey.get();
        return key != KeybindSetting.NONE && mc.currentScreen == null && Keyboard.isCreated() && Display.isActive()
                && Keyboard.isKeyDown(key);
    }

    @Override
    protected float modifyFov(float fov) {
        boolean holding = holding();
        applySmoothCamera(holding && smooth.get());
        return fov / level.update(holding, factor.getFloat(), animated.get(), System.nanoTime());
    }

    @Override
    protected boolean onScroll(int direction) {
        if (!wheel.get() || !holding()) {
            return false;
        }
        level.scroll(direction, factor.getFloat());
        return true;
    }

    @Override
    protected void onTick() {
        // Cobre a abertura de telas, quando o campo de visão pode deixar de ser consultado.
        if (!holding()) {
            applySmoothCamera(false);
        }
    }

    @Override
    protected void onDisable() {
        level.reset();
        applySmoothCamera(false);
    }

    @Override
    protected void onShutdown() {
        applySmoothCamera(false);
    }

    /** Guarda a preferência do jogador ao aproximar e a devolve ao soltar. */
    private void applySmoothCamera(boolean wanted) {
        Minecraft mc = Minecraft.getMinecraft();
        if (wanted == smoothApplied || mc == null || mc.gameSettings == null) {
            return;
        }
        if (wanted) {
            previousSmooth = mc.gameSettings.smoothCamera;
            mc.gameSettings.smoothCamera = true;
        } else {
            mc.gameSettings.smoothCamera = previousSmooth;
        }
        smoothApplied = wanted;
    }
}
