package com.yinclient.moderno.mixin;

import com.yinclient.moderno.ui.YinChatView;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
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

    @Inject(method = "init", at = @At("TAIL"))
    private void yin$tabs(CallbackInfo info) {
        Screen self = this;
        // Só o chat comum: a tela de dormir também é um ChatScreen.
        if (self.getClass() == ChatScreen.class) {
            YinChatView.gameChatOpened(self, input == null ? "" : input.getValue());
        }
        int x = 2;
        for (String[] tab : YinChatView.tabs()) {
            String id = tab[0];
            int width = font.width(com.yinclient.staff.common.ChatText.plain(tab[1], 40)) + 12;
            Button button = Button.builder(Component.literal(tab[1]), pressed -> YinChatView.openTab(id,
                    input == null ? "" : input.getValue(), self))
                    .bounds(x, YinChatView.tabTop(this.height), width, 14).build();
            button.active = !YinChatView.SERVER.equals(id);
            addRenderableWidget(button);
            x += width + 2;
        }
    }
}
