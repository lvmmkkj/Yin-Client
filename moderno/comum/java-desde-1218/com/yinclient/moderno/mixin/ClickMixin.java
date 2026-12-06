package com.yinclient.moderno.mixin;

import com.yinclient.moderno.core.Hooks;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Os botões do client no chat não chegam ao servidor. */
@Mixin(ClientPacketListener.class)
public class ClickMixin {

    @Inject(method = "sendUnattendedCommand", at = @At("HEAD"), cancellable = true)
    private void yin$click(String command, Screen screen, CallbackInfo callback) {
        if (Hooks.command(command)) {
            callback.cancel();
        }
    }
}
