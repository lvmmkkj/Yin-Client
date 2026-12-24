package com.yinclient.moderno.mixin;

import com.yinclient.moderno.GameCanvas;
import com.yinclient.moderno.core.Hooks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Abre espaço no nome e desenha o ícone de cargo na lista do Tab. */
@Mixin(PlayerTabOverlay.class)
public class TabMixin {

    @Inject(method = "getNameForDisplay", at = @At("RETURN"), cancellable = true)
    private void yin$room(PlayerInfo info, CallbackInfoReturnable<Component> callback) {
        Component name = callback.getReturnValue();
        if (Hooks.tabRoom(info)) {
            // Espaço de largura fixa: com qualquer fonte, o ícone não cobre o nick.
            name = Component.empty().append(com.yinclient.moderno.NameIcon.of('\ue020')).append(name);
        }
        if (Hooks.tabPingNumbers()) {
            // O número ocupa mais que as barrinhas: alarga a coluna.
            name = Component.empty().append(name).append("     ");
        }
        callback.setReturnValue(name);
    }

    @Inject(method = "extractPingIcon", at = @At("HEAD"), cancellable = true)
    private void yin$icon(GuiGraphicsExtractor graphics, int width, int x, int y, PlayerInfo info, CallbackInfo callback) {
        Minecraft mc = Minecraft.getInstance();
        // O jogo desenha o rosto antes do nome nesses dois casos.
        boolean faces = mc.isLocalServer() || mc.getConnection() != null && mc.getConnection().getConnection().isEncrypted();
        GameCanvas canvas = new GameCanvas(graphics, mc.font);
        Hooks.tabIcon(canvas, info, x + (faces ? 9 : 0) + 1, y);
        if (Hooks.tabPing(canvas, info.getLatency(), width, x, y)) {
            callback.cancel();
        }
    }
}
