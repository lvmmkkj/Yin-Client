package com.yinclient.moderno.mixin;

import com.yinclient.moderno.ui.YinChatView;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Abas Servidor, Yin Global e Staff em cima do chat do servidor. */
@Mixin(ChatScreen.class)
public abstract class ChatTabsMixin extends Screen {

    @Shadow
    protected EditBox input;

    protected ChatTabsMixin(Component title) {
        super(title);
    }

    /** O que estava escrito quando a tela saiu: o assistente passa por cima do chat e volta. */
    @Unique
    private String yin$draft;

    @Inject(method = "removed", at = @At("HEAD"))
    private void yin$keep(CallbackInfo info) {
        yin$draft = input == null ? null : input.getValue();
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void yin$tabs(CallbackInfo info) {
        Screen self = this;
        if (yin$draft != null && input != null) {
            input.setValue(yin$draft);
        }
        YinChatView.gameChat(self, () -> input == null ? "" : input.getValue());
        // Só o chat comum: a tela de dormir também é um ChatScreen.
        if (self.getClass() == ChatScreen.class) {
            YinChatView.gameChatOpened(self, input == null ? "" : input.getValue());
        }
    }
}
