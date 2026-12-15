package com.yinclient.moderno.mixin;

import com.yinclient.moderno.core.Hooks;
import net.minecraft.client.multiplayer.ClientPacketListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** O que o jogador digita passa primeiro pelo client: o chat global do Yin não vai ao servidor de jogo. */
@Mixin(ClientPacketListener.class)
public class ChatSendMixin {

    @Inject(method = "sendChat", at = @At("HEAD"), cancellable = true)
    private void yin$chat(String message, CallbackInfo callback) {
        if (Hooks.typed(message)) {
            callback.cancel();
        }
    }

    @Inject(method = "sendCommand", at = @At("HEAD"), cancellable = true)
    private void yin$command(String command, CallbackInfo callback) {
        if (Hooks.typed("/" + command)) {
            callback.cancel();
        }
    }
}
