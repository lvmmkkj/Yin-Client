package com.yinclient.mixin;

import com.yinclient.core.ClientCore;
import net.minecraft.client.gui.GuiScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Retém os comandos de equipe antes do histórico e do envio. A injeção é obrigatória: se
 * falhar, o jogo não abre, em vez de enviar uma senha ao servidor de jogo.
 */
@Mixin(GuiScreen.class)
public class MixinGuiScreen {

    @Inject(method = "sendChatMessage(Ljava/lang/String;Z)V", at = @At("HEAD"), cancellable = true, require = 1)
    private void yinclient$staffCommand(String message, boolean addToChat, CallbackInfo ci) {
        if (ClientCore.getInstance().onChatCommand(message)) {
            ci.cancel();
        }
    }
}
