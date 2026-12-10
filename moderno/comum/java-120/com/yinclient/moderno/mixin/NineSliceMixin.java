package com.yinclient.moderno.mixin;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * A 1.20.1 guarda os botões na mesma imagem da hotbar, sem sprites próprios: os botões e o slider passam a
 * ler folhas só com o visual do Yin. A 1.20.4 já usa sprites, e isto não encontra o método nela.
 */
@Mixin(GuiGraphics.class)
public class NineSliceMixin {

    @Unique
    private static final ResourceLocation YIN_WIDGETS = new ResourceLocation("minecraft", "textures/gui/widgets.png");
    @Unique
    private static final ResourceLocation YIN_SLIDER = new ResourceLocation("minecraft", "textures/gui/slider.png");
    @Unique
    private static final ResourceLocation YIN_BUTTONS = new ResourceLocation("yinclient", "textures/gui/botoes-1201.png");
    @Unique
    private static final ResourceLocation YIN_SLIDER_SHEET = new ResourceLocation("yinclient", "textures/gui/slider-1201.png");

    @ModifyVariable(method = "blitNineSliced(Lnet/minecraft/resources/ResourceLocation;IIIIIIIIII)V",
            at = @At("HEAD"), argsOnly = true, require = 0)
    private ResourceLocation yin$sheet(ResourceLocation texture) {
        if (YIN_WIDGETS.equals(texture)) {
            return YIN_BUTTONS;
        }
        return YIN_SLIDER.equals(texture) ? YIN_SLIDER_SHEET : texture;
    }
}
