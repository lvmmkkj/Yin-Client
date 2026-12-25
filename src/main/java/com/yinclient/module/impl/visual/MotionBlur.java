package com.yinclient.module.impl.visual;

import com.yinclient.mixin.EntityRendererAccessor;
import com.yinclient.module.Category;
import com.yinclient.module.Module;
import com.yinclient.setting.ModeSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.shader.ShaderGroup;
import net.minecraft.util.ResourceLocation;

/** Rastro de movimento, com o shader de persistência que o próprio jogo traz. */
public class MotionBlur extends Module {

    private static final String PREFIX = "yinclient:shaders/post/motionblur_";

    private final ModeSetting strength = register(new ModeSetting("Intensidade", "Média", "Leve", "Média", "Forte"));

    public MotionBlur() {
        super("Motion Blur", "Deixa um rastro leve no movimento.", Category.VISUAL);
    }

    private static String current(Minecraft mc) {
        ShaderGroup group = mc.entityRenderer.getShaderGroup();
        return group == null ? null : group.getShaderGroupName();
    }

    @Override
    protected void onTick() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld == null || !OpenGlHelper.shadersSupported) {
            return;
        }
        String wanted = PREFIX + ("Leve".equals(strength.get()) ? "1" : "Forte".equals(strength.get()) ? "3" : "2")
                + ".json";
        String loaded = current(mc);
        // Um shader que não é nosso (visão de creeper, outro mod) fica como está.
        if (loaded == null || loaded.startsWith(PREFIX) && !loaded.equals(wanted)) {
            ((EntityRendererAccessor) mc.entityRenderer).yinclient$loadShader(new ResourceLocation(wanted));
        }
    }

    @Override
    protected void onDisable() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.entityRenderer != null) {
            String loaded = current(mc);
            if (loaded != null && loaded.startsWith(PREFIX)) {
                mc.entityRenderer.stopUseShader();
            }
        }
    }
}
