package com.yinclient.mixin;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Os botões e controles deslizantes do jogo com a folha do Yin, como nas versões novas. */
@Mixin(GuiButton.class)
public class MixinGuiButton {

    @Unique
    private static final ResourceLocation YINCLIENT$SHEET =
            new ResourceLocation("yinclient", "textures/gui/botoes.png");

    @Redirect(method = "drawButton", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/texture/TextureManager;bindTexture("
                    + "Lnet/minecraft/util/ResourceLocation;)V"))
    private void yinclient$sheet(TextureManager textures, ResourceLocation original) {
        textures.bindTexture(YINCLIENT$SHEET);
    }
}
