package com.yinclient.mixin;

import com.yinclient.render.Scissor;
import com.yinclient.ui.menu.MenuBackground;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiSlot;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** As listas do jogo (servidores, mundos, opções) sem a terra atrás nem nas faixas de cima e de baixo. */
@Mixin(GuiSlot.class)
public class MixinGuiSlot {

    @Shadow
    public int width;
    @Shadow
    public int height;
    @Shadow
    public int top;
    @Shadow
    public int bottom;
    @Shadow
    public int left;
    @Shadow
    public int right;

    @Inject(method = "drawContainerBackground", at = @At("HEAD"), cancellable = true, remap = false)
    private void yinclient$list(Tessellator tessellator, CallbackInfo info) {
        Gui.drawRect(left, top, right, bottom, 0x70000000);
        GlStateManager.color(1, 1, 1, 1);
        info.cancel();
    }

    /** As faixas continuam opacas: escondem as linhas que rolam para fora da lista. */
    @Inject(method = "overlayBackground", at = @At("HEAD"), cancellable = true)
    private void yinclient$bands(int startY, int endY, int startAlpha, int endAlpha, CallbackInfo info) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld == null) {
            try (Scissor ignored = new Scissor(left, startY, width, endY - startY,
                    new ScaledResolution(mc).getScaleFactor())) {
                MenuBackground.draw(mc.currentScreen == null ? width : mc.currentScreen.width,
                        mc.currentScreen == null ? height : mc.currentScreen.height);
            }
        } else {
            Gui.drawRect(left, startY, left + width, endY, 0xFF0B0E15);
        }
        GlStateManager.enableBlend();
        GlStateManager.color(1, 1, 1, 1);
        info.cancel();
    }
}
