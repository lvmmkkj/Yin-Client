package com.yinclient.mixin;

import com.yinclient.core.ClientCore;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiNewChat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Só a primeira chamada de desenho é o fundo das linhas; as outras são a barra de rolagem. */
@Mixin(GuiNewChat.class)
public class MixinGuiNewChat {

    /** Com a aba do Yin aberta, o chat do servidor some, para as duas conversas não se sobreporem. */
    @Inject(method = "drawChat", at = @At("HEAD"), cancellable = true, require = 1)
    private void yinclient$hideUnderYinChat(int updateCounter, CallbackInfo ci) {
        if (net.minecraft.client.Minecraft.getMinecraft().currentScreen instanceof com.yinclient.ui.staff.YinChatScreen) {
            ci.cancel();
        }
    }

    @Redirect(method = "drawChat", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiNewChat;drawRect(IIIII)V", ordinal = 0))
    private void yinclient$background(int left, int top, int right, int bottom, int color) {
        int chosen = ClientCore.getInstance().getModules().chatBackground(color);
        if (chosen >>> 24 != 0) {
            Gui.drawRect(left, top, right, bottom, chosen);
        }
    }

    // Com o chat arrastado, os cliques nas mensagens são procurados no lugar original.
    @org.spongepowered.asm.mixin.injection.ModifyVariable(method = "getChatComponent", at = @At("HEAD"),
            ordinal = 0, argsOnly = true)
    private int yinclient$chatX(int mouseX) {
        return mouseX - com.yinclient.staff.client.ChatWindows.shiftX()
                * new net.minecraft.client.gui.ScaledResolution(net.minecraft.client.Minecraft.getMinecraft())
                        .getScaleFactor();
    }

    @org.spongepowered.asm.mixin.injection.ModifyVariable(method = "getChatComponent", at = @At("HEAD"),
            ordinal = 1, argsOnly = true)
    private int yinclient$chatY(int mouseY) {
        return mouseY + com.yinclient.staff.client.ChatWindows.shiftY()
                * new net.minecraft.client.gui.ScaledResolution(net.minecraft.client.Minecraft.getMinecraft())
                        .getScaleFactor();
    }
}