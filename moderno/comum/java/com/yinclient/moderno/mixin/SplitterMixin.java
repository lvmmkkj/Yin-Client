package com.yinclient.moderno.mixin;

import com.yinclient.moderno.game.Masks;
import net.minecraft.client.StringSplitter;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** A largura medida acompanha o texto que será desenhado. */
@Mixin(StringSplitter.class)
public class SplitterMixin {

    @ModifyVariable(method = "stringWidth(Ljava/lang/String;)F", at = @At("HEAD"), argsOnly = true)
    private String yin$string(String text) {
        return Masks.string(text);
    }

    @ModifyVariable(method = "stringWidth(Lnet/minecraft/network/chat/FormattedText;)F", at = @At("HEAD"),
            argsOnly = true)
    private FormattedText yin$text(FormattedText text) {
        return Masks.text(text);
    }

    @ModifyVariable(method = "stringWidth(Lnet/minecraft/util/FormattedCharSequence;)F", at = @At("HEAD"),
            argsOnly = true)
    private FormattedCharSequence yin$sequence(FormattedCharSequence text) {
        return Masks.sequence(text);
    }
}
