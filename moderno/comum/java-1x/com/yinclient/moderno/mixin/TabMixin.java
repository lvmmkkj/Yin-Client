package com.yinclient.moderno.mixin;

import com.yinclient.moderno.GameCanvas;
import com.yinclient.moderno.core.Hooks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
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
        if (Hooks.tabRoom(info)) {
            callback.setReturnValue(Component.literal("   ").append(callback.getReturnValue()));
        }
    }

    @Inject(method = "renderPingIcon", at = @At("HEAD"))
    private void yin$icon(GuiGraphics graphics, int width, int x, int y, PlayerInfo info, CallbackInfo callback) {
        Minecraft mc = Minecraft.getInstance();
        // O jogo desenha o rosto antes do nome nesses dois casos.
        boolean faces = mc.isLocalServer() || mc.getConnection() != null && mc.getConnection().getConnection().isEncrypted();
        Hooks.tabIcon(new GameCanvas(graphics, mc.font), info, x + (faces ? 9 : 0) + 1, y);
    }
}
