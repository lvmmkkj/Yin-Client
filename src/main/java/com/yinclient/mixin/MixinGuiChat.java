package com.yinclient.mixin;

import com.yinclient.staff.client.StaffCommands;
import com.yinclient.ui.staff.YinChatScreen;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A tecla Tab manda o texto digitado ao servidor; não com um comando de equipe. Também desenha as
 * abas Servidor, Yin Global e Staff em cima do chat.
 */
@Mixin(GuiChat.class)
public abstract class MixinGuiChat extends GuiScreen {

    @Shadow
    protected GuiTextField inputField;

    @Inject(method = "sendAutocompleteRequest", at = @At("HEAD"), cancellable = true, require = 1)
    private void yinclient$keepPrivate(String leftOfCursor, String full, CallbackInfo ci) {
        if (StaffCommands.isPrivate(leftOfCursor) || StaffCommands.isPrivate(full)) {
            ci.cancel();
        }
    }

    @Inject(method = "drawScreen", at = @At("TAIL"), require = 1)
    private void yinclient$drawTabs(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        YinChatScreen.dragServer(fontRendererObj, mouseX, mouseY, width, height);
        YinChatScreen.drawTabs(fontRendererObj, "servidor", mouseX, mouseY, height);
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true, require = 1)
    private void yinclient$clickTab(int mouseX, int mouseY, int button, CallbackInfo ci) {
        if (YinChatScreen.serverMenuAt(fontRendererObj, mouseX, mouseY, height, button)) {
            ci.cancel();
            return;
        }
        String tab = YinChatScreen.tabAt(fontRendererObj, mouseX, mouseY, height);
        if (tab != null) {
            ci.cancel();
            if (!"servidor".equals(tab)) {
                YinChatScreen.open(tab, inputField == null ? "" : inputField.getText());
            }
        }
    }
}
