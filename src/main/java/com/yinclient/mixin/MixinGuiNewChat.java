package com.yinclient.mixin;

import com.yinclient.core.ClientCore;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiNewChat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Só a primeira chamada de desenho é o fundo das linhas; as outras são a barra de rolagem. */
@Mixin(GuiNewChat.class)
public class MixinGuiNewChat {

    @Redirect(method = "drawChat", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiNewChat;drawRect(IIIII)V", ordinal = 0))
    private void yinclient$background(int left, int top, int right, int bottom, int color) {
        int chosen = ClientCore.getInstance().getModules().chatBackground(color);
        if (chosen >>> 24 != 0) {
            Gui.drawRect(left, top, right, bottom, chosen);
        }
    }
}
