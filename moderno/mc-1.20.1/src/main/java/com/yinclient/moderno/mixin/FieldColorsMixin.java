package com.yinclient.moderno.mixin;

import com.yinclient.render.Theme;
import net.minecraft.client.gui.components.EditBox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** Na 1.20.1 o campo de texto é pintado com cores fixas: borda cinza ou branca e fundo preto. Usa as do Yin. */
@Mixin(EditBox.class)
public class FieldColorsMixin {

    @ModifyConstant(method = "renderWidget", constant = @Constant(intValue = -6250336), require = 0)
    private int yin$border(int original) {
        return Theme.BORDER | 0xFF000000;
    }

    @ModifyConstant(method = "renderWidget", constant = @Constant(intValue = -1, ordinal = 0), require = 0)
    private int yin$focused(int original) {
        return Theme.ACCENT | 0xFF000000;
    }

    @ModifyConstant(method = "renderWidget", constant = @Constant(intValue = -16777216), require = 0)
    private int yin$inside(int original) {
        return Theme.SURFACE | 0xFF000000;
    }
}
