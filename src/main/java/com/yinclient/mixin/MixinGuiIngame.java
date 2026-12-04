package com.yinclient.mixin;

import com.yinclient.core.ClientCore;
import net.minecraft.client.gui.GuiIngame;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.scoreboard.ScoreObjective;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** O Forge 1.8.9 não tem evento para a barra lateral do placar. */
@Mixin(GuiIngame.class)
public class MixinGuiIngame {

    @Inject(method = "renderScoreboard", at = @At("HEAD"), cancellable = true)
    private void yinclient$scoreboard(ScoreObjective objective, ScaledResolution resolution, CallbackInfo ci) {
        if (ClientCore.getInstance().getModules().hidesScoreboard()) {
            ci.cancel();
        }
    }
}
