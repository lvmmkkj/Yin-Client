package com.yinclient.moderno.mixin;

import com.yinclient.moderno.core.Hooks;
import net.minecraft.client.gui.components.ChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Avisa quando o chat está sendo desenhado, para o fundo das linhas poder ser trocado. */
@Mixin(ChatComponent.class)
public class ChatDepthMixin {

    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void yin$enter(CallbackInfo info) {
        if (Hooks.yinChatOpen && !Hooks.chatStudio) {
            info.cancel();
            return;
        }
        Hooks.chatDepth++;
    }

    @Inject(method = "extractRenderState", at = @At("RETURN"))
    private void yin$leave(CallbackInfo info) {
        Hooks.chatDepth = Math.max(0, Hooks.chatDepth - 1);
    }
}
