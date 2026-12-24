package com.yinclient.mixin;

import com.yinclient.ui.menu.MenuBackground;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Fora de um mundo, o fundo do client no lugar da terra (mundos, servidores, opções, criar mundo). */
@Mixin(GuiScreen.class)
public class MixinGuiBackground {

    @Shadow
    public int width;
    @Shadow
    public int height;

    @Inject(method = "drawBackground", at = @At("HEAD"), cancellable = true)
    private void yinclient$background(int tint, CallbackInfo info) {
        if (Minecraft.getMinecraft().theWorld == null) {
            MenuBackground.draw(width, height);
            info.cancel();
        }
    }
}
