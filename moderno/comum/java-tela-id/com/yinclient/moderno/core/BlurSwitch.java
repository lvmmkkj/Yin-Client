package com.yinclient.moderno.core;

import com.yinclient.moderno.mixin.MotionBlurMixin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;

/** Liga o efeito do Motion Blur sem tirar o de outra origem (visão de creeper, outro mod). */
public final class BlurSwitch {

    private BlurSwitch() {
    }

    /** @param level 0 desliga; 1 a 3 são as intensidades. */
    public static void apply(int level) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        GameRenderer renderer = mc.gameRenderer;
        String loaded = renderer.currentPostEffect() == null ? null : renderer.currentPostEffect().toString();
        boolean ours = loaded != null && loaded.startsWith("yinclient:");
        if (level == 0) {
            if (ours) {
                renderer.clearPostEffect();
            }
            return;
        }
        ResourceLocation wanted = ResourceLocation.fromNamespaceAndPath("yinclient", "motionblur_" + level);
        if (loaded == null || ours && !loaded.equals(wanted.toString())) {
            ((MotionBlurMixin) renderer).yin$load(wanted);
        }
    }
}
