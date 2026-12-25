package com.yinclient.moderno.mixin;

import com.mojang.blaze3d.platform.NativeImage;
import com.yinclient.moderno.module.GlintColorizer;
import net.minecraft.client.renderer.texture.TextureContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Glint Colorizer: recolore a textura do brilho quando o jogo a lê. */
@Mixin(TextureContents.class)
public class GlintMixin {

    @Inject(method = "load", at = @At("RETURN"))
    private static void yin$tint(@Coerce Object resources, @Coerce Object id,
                                 CallbackInfoReturnable<TextureContents> callback) {
        if (!id.toString().endsWith("misc/enchanted_glint_item.png")) {
            return;
        }
        NativeImage image = callback.getReturnValue().image();
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                image.setPixel(x, y, GlintColorizer.tint(image.getPixel(x, y), false));
            }
        }
    }
}
