package com.yinclient.moderno.mixin;

import com.yinclient.moderno.core.Hooks;
import net.minecraft.client.gui.font.FontTexture;
import net.minecraft.client.renderer.texture.AbstractTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Com a fonte do Yin, as letras são suavizadas: nos menus o texto é reduzido e o filtro de ponto serrilhava. */
@Mixin(FontTexture.class)
public class FontTextureMixin {

    @Inject(method = "<init>*", at = @At("RETURN"))
    private void yin$smooth(CallbackInfo callback) {
        if (Hooks.smoothFont) {
            ((AbstractTexture) (Object) this).setFilter(true, false);
        }
    }
}
