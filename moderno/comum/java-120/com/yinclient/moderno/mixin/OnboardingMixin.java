package com.yinclient.moderno.mixin;

import com.yinclient.moderno.GameCanvas;
import com.yinclient.moderno.core.Hooks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.AccessibilityOnboardingScreen;
import net.minecraft.client.renderer.PanoramaRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Na 1.20 a tela de boas-vindas da primeira abertura desenha o panorama direto, sem passar pela tela base:
 * troca pelo fundo do Yin.
 */
@Mixin(AccessibilityOnboardingScreen.class)
public class OnboardingMixin {

    @Redirect(method = {"render", "renderBackground"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/PanoramaRenderer;render(FF)V"))
    private void yin$background(PanoramaRenderer panorama, float delta, float alpha, GuiGraphics graphics,
                                int mouseX, int mouseY, float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (!Hooks.menuBackground(new GameCanvas(graphics, mc.font), graphics.guiWidth(), graphics.guiHeight())) {
            panorama.render(delta, alpha);
        }
    }
}
