package com.yinclient.module.impl.visual;

import com.yinclient.module.Category;
import com.yinclient.module.Module;
import com.yinclient.setting.NumberSetting;
import net.minecraft.client.Minecraft;
import org.lwjgl.input.Keyboard;

/** Aumenta o gamma além do limite do menu de vídeo. */
public class Fullbright extends Module {

    private static final float VANILLA_MAX = 1.0F;

    private final NumberSetting gamma = register(new NumberSetting("Gamma", 10.0, 2.0, 15.0, 0.5));
    private float previousGamma = VANILLA_MAX;

    public Fullbright() {
        super("Fullbright", "Ilumina áreas escuras.", Category.VISUAL, Keyboard.KEY_G);
    }

    @Override
    protected void onEnable() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.gameSettings == null) {
            return;
        }
        // Um valor acima do máximo vanilla é resto de uma sessão anterior, não a escolha do jogador.
        float current = mc.gameSettings.gammaSetting;
        previousGamma = current <= VANILLA_MAX ? current : VANILLA_MAX;
        mc.gameSettings.gammaSetting = gamma.getFloat();
    }

    @Override
    protected void onTick() {
        Minecraft.getMinecraft().gameSettings.gammaSetting = gamma.getFloat();
    }

    @Override
    protected void onDisable() {
        restore();
    }

    @Override
    protected void onShutdown() {
        if (isEnabled()) {
            restore();
        }
    }

    /** Também grava o options.txt, que pode ter sido salvo com o gamma alterado. */
    private void restore() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.gameSettings == null) {
            return;
        }
        mc.gameSettings.gammaSetting = previousGamma;
        mc.gameSettings.saveOptions();
    }
}
