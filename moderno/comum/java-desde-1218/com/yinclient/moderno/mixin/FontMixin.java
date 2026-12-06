package com.yinclient.moderno.mixin;

import com.yinclient.moderno.game.Masks;
import net.minecraft.client.gui.Font;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Todo texto desenhado passa por aqui. */
@Mixin(Font.class)
public class FontMixin {

    @ModifyVariable(method = "prepareText(Ljava/lang/String;FFIZI)Lnet/minecraft/client/gui/Font$PreparedText;", at = @At("HEAD"), argsOnly = true)
    private String yin$string(String text) {
        return Masks.string(text);
    }

    @ModifyVariable(method = {
            "prepareText(Lnet/minecraft/util/FormattedCharSequence;FFIZI)Lnet/minecraft/client/gui/Font$PreparedText;",
            "prepareText(Lnet/minecraft/util/FormattedCharSequence;FFIZZI)Lnet/minecraft/client/gui/Font$PreparedText;"
    }, at = @At("HEAD"), argsOnly = true)
    private FormattedCharSequence yin$sequence(FormattedCharSequence text) {
        return Masks.sequence(text);
    }
}
