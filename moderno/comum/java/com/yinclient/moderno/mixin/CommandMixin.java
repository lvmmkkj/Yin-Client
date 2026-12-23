package com.yinclient.moderno.mixin;

import com.yinclient.moderno.core.Hooks;
import net.minecraft.client.multiplayer.ClientPacketListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Comandos do client digitados no chat (/yin, /loginstaff...) não saem do computador. */
@Mixin(ClientPacketListener.class)
public class CommandMixin {

    @Inject(method = "sendCommand", at = @At("HEAD"), cancellable = true)
    private void yin$typed(String command, CallbackInfo callback) {
        if (Hooks.chatCommand("/" + command)) {
            callback.cancel();
        }
    }
}
