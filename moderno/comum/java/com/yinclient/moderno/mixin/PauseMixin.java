package com.yinclient.moderno.mixin;

import com.yinclient.moderno.core.Hooks;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** O acesso ao menu do client na pausa, no pé da tela como no 1.8.9. */
@Mixin(PauseScreen.class)
public abstract class PauseMixin extends Screen {

    protected PauseMixin(Component title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void yin$mods(CallbackInfo info) {
        // A pausa sem menu (F3 + Esc) tem só o título: ali não entra botão.
        if (children().size() > 2) {
            addRenderableWidget(Button.builder(Component.literal("Mods do Yin Client"), button -> Hooks.openMenu())
                    .bounds(this.width / 2 - 100, this.height - 26, 200, 20).build());
        }
    }
}
