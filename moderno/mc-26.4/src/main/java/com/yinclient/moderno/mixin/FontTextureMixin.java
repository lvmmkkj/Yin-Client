package com.yinclient.moderno.mixin;

import com.yinclient.moderno.core.Hooks;
import com.mojang.renderpearl.api.textures.FilterMode;
import net.minecraft.client.gui.font.FontTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Com a fonte do Yin, as letras são suavizadas: nos menus o texto é reduzido e o filtro de ponto serrilhava. */
@Mixin(FontTexture.class)
public class FontTextureMixin {

    @ModifyArg(method = "<init>*", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/SamplerCache;getRepeat(Lcom/mojang/renderpearl/api/textures/FilterMode;)Lcom/mojang/renderpearl/api/textures/GpuSampler;"), index = 0)
    private FilterMode yin$smooth(FilterMode mode) {
        return Hooks.smoothFont ? FilterMode.LINEAR : mode;
    }
}
