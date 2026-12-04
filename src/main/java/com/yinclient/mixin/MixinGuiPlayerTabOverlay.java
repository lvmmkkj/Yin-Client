package com.yinclient.mixin;

import com.yinclient.core.ClientCore;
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
        String role = ClientCore.getInstance().tabRole(info);
        String suffix = ClientCore.getInstance().getModules().tabSuffix(info);
        if (!role.isEmpty() || !suffix.isEmpty()) {
            callback.setReturnValue(role + callback.getReturnValue() + suffix);
        }
    }

    @Inject(method = "drawPing", at = @At("HEAD"), cancellable = true)
    private void yinclient$tabPing(int columnWidth, int x, int y, NetworkPlayerInfo info, CallbackInfo callback) {
        if (ClientCore.getInstance().getModules().tabPing(info, getPlayerName(info), columnWidth, x, y)) {
            callback.cancel();
        }
    }
}
