package com.yinclient.moderno.mixin;

import com.mojang.blaze3d.platform.NativeImage;
import com.yinclient.moderno.module.GlintColorizer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Glint Colorizer: recolore a textura do brilho quando o jogo a lê. */
@Mixin(targets = "net.minecraft.client.renderer.texture.SimpleTexture$TextureImage")
public abstract class GlintMixin {

    @Shadow
    public abstract NativeImage getImage() throws java.io.IOException;

    @Inject(method = "load", at = @At("RETURN"))
    private static void yin$tint(ResourceManager resources, ResourceLocation id,
                                 CallbackInfoReturnable<Object> callback) {
        if (!id.getPath().equals("textures/misc/enchanted_glint_item.png")) {
            return;
        }
        try {
            NativeImage image = ((GlintMixin) callback.getReturnValue()).getImage();
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    image.setPixelRGBA(x, y, GlintColorizer.tint(image.getPixelRGBA(x, y), true));
                }
            }
        } catch (java.io.IOException e) {
            // Sem imagem, o jogo mesmo avisa; o brilho fica como está.
        }
    }
}
