package com.yinclient.mixin;

import com.yinclient.core.ClientCore;
import com.yinclient.module.impl.pvp.TabEditor;
import com.yinclient.render.NameBadge;
import com.yinclient.render.RoleBadge;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.gui.GuiPlayerTabOverlay;
import net.minecraft.client.network.NetworkPlayerInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GuiPlayerTabOverlay.class)
public abstract class MixinGuiPlayerTabOverlay {

    @Shadow
    public abstract String getPlayerName(NetworkPlayerInfo info);

    @Inject(method = "getPlayerName", at = @At("RETURN"), cancellable = true)
    private void yinclient$tabName(NetworkPlayerInfo info, CallbackInfoReturnable<String> callback) {
        // Espaço para o ícone, desenhado junto com o ping.
        String room = ClientCore.getInstance().tabBadge(info) == null ? "" : TabEditor.room(RoleBadge.SIZE + 2);
        String suffix = ClientCore.getInstance().getModules().tabSuffix(info);
        if (!room.isEmpty() || !suffix.isEmpty()) {
            callback.setReturnValue(room + callback.getReturnValue() + suffix);
        }
    }

    @Inject(method = "drawPing", at = @At("HEAD"), cancellable = true)
    private void yinclient$tabPing(int columnWidth, int x, int y, NetworkPlayerInfo info, CallbackInfo callback) {
        NameBadge.Icon badge = ClientCore.getInstance().tabBadge(info);
        if (badge != null) {
            Minecraft mc = Minecraft.getMinecraft();
            // O jogo desenha o rosto antes do nome nesses dois casos.
            boolean faces = mc.isIntegratedServerRunning() || mc.getNetHandler() != null
                    && mc.getNetHandler().getNetworkManager().getIsencrypted();
            // Um a menos que o espaço: fica da altura das letras.
            GlStateManager.pushMatrix();
            GlStateManager.translate(x + (faces ? 9 : 0) + 1, y + 0.5F, 0);
            GlStateManager.scale(0.875F, 0.875F, 1);
            badge.draw(0, 0);
            GlStateManager.popMatrix();
            GlStateManager.enableBlend();
        }
        if (ClientCore.getInstance().getModules().tabPing(info, getPlayerName(info), columnWidth, x, y)) {
            callback.cancel();
        }
    }
}
