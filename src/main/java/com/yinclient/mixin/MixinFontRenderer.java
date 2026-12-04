package com.yinclient.mixin;

import com.yinclient.core.ClientCore;
import net.minecraft.client.gui.FontRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Permite trocar textos antes de serem desenhados e medidos. */
@Mixin(FontRenderer.class)
public abstract class MixinFontRenderer {

    @ModifyVariable(method = "renderString", at = @At("HEAD"), ordinal = 0, argsOnly = true)
    private String yinclient$drawnText(String text) {
        return ClientCore.getInstance().getModules().modifyText(text);
    }

    @ModifyVariable(method = "getStringWidth", at = @At("HEAD"), ordinal = 0, argsOnly = true)
    private String yinclient$measuredText(String text) {
        return ClientCore.getInstance().getModules().modifyText(text);
    }
}
