package com.yinclient.moderno.mixin;

import com.yinclient.moderno.GameCanvas;
import com.yinclient.moderno.core.Hooks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Telas do jogo fora de um mundo (mundos, servidores, opções) com o fundo do client em vez do panorama, a partir
 * da 1.21, ou da terra, na 1.20. Cada injeção só existe em parte das versões, por isso nenhuma é obrigatória.
 */
@Mixin(Screen.class)
public class MenuBackgroundMixin {

    @Shadow
    public int width;
    @Shadow
    public int height;

    @Inject(method = "renderPanorama", at = @At("HEAD"), cancellable = true, require = 0)
    private void yin$panorama(GuiGraphics graphics, float delta, CallbackInfo info) {
        if (Hooks.menuBackground(new GameCanvas(graphics, Minecraft.getInstance().font), width, height)) {
            info.cancel();
        }
    }

    /** Sem o desfoque sobre o fundo do client, que já é escuro e liso. */
    @Inject(method = "renderBlurredBackground", at = @At("HEAD"), cancellable = true, require = 0)
    private void yin$blur(CallbackInfo info) {
        if (Minecraft.getInstance().level == null && Hooks.menuBackgroundOn()) {
            info.cancel();
        }
    }

    @Inject(method = "renderDirtBackground", at = @At("HEAD"), cancellable = true, require = 0)
    private void yin$dirt(GuiGraphics graphics, CallbackInfo info) {
        if (Minecraft.getInstance().level == null
                && Hooks.menuBackground(new GameCanvas(graphics, Minecraft.getInstance().font), width, height)) {
            info.cancel();
        }
    }
}
