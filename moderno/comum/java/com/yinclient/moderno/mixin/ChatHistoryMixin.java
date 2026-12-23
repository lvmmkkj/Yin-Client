package com.yinclient.moderno.mixin;

import com.yinclient.staff.client.StaffCommands;
import net.minecraft.client.gui.components.ChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A senha da equipe não fica no histórico do chat, que o jogo grava em disco. */
@Mixin(ChatComponent.class)
public class ChatHistoryMixin {

    @Inject(method = "addRecentChat", at = @At("HEAD"), cancellable = true)
    private void yin$forget(String message, CallbackInfo callback) {
        if (StaffCommands.isPrivate(message)) {
            callback.cancel();
        }
    }
}
