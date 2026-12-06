package com.yinclient.moderno.mixin;

import com.yinclient.moderno.core.Hooks;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Troca a cor do fundo das linhas do chat: é o retângulo preto que começa em x = -4. */
@Mixin(GuiGraphicsExtractor.class)
public class ChatFillMixin {

    private boolean yin$busy;

    @Inject(method = "fill(IIIII)V", at = @At("HEAD"), cancellable = true)
    private void yin$background(int x1, int y1, int x2, int y2, int color, CallbackInfo info) {
        if (yin$busy || Hooks.chatDepth == 0 || x1 != -4 || (color & 0xFFFFFF) != 0 || color >>> 24 == 0) {
            return;
        }
        int changed = Hooks.chatBackground(color);
        if (changed != color) {
            yin$busy = true;
            try {
                ((GuiGraphicsExtractor) (Object) this).fill(x1, y1, x2, y2, changed);
            } finally {
                yin$busy = false;
            }
            info.cancel();
        }
    }
}
