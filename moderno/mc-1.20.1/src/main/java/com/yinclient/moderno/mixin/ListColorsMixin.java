package com.yinclient.moderno.mixin;

import com.yinclient.render.Theme;
import net.minecraft.client.gui.components.AbstractScrollWidget;
import net.minecraft.client.gui.components.AbstractSelectionList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * Na 1.20.1 as listas e as caixas com rolagem são pintadas com cores fixas (borda branca ou cinza, fundo preto
 * e barra cinza); passam a usar as cores do Yin.
 */
@Mixin({AbstractSelectionList.class, AbstractScrollWidget.class})
public class ListColorsMixin {

    @ModifyConstant(method = {"render", "renderScrollBar"}, constant = @Constant(intValue = -8355712), require = 0)
    private int yin$thumb(int original) {
        return Theme.ACCENT | 0xFF000000;
    }

    @ModifyConstant(method = {"render", "renderScrollBar"}, constant = @Constant(intValue = -4144960), require = 0)
    private int yin$thumbLight(int original) {
        return Theme.ACCENT | 0xFF000000;
    }

    @ModifyConstant(method = {"renderItem", "renderBorder"}, constant = @Constant(intValue = -1), require = 0)
    private int yin$focused(int original) {
        return Theme.ACCENT | 0xFF000000;
    }

    @ModifyConstant(method = "renderItem", constant = @Constant(intValue = -8355712), require = 0)
    private int yin$border(int original) {
        return Theme.BORDER | 0xFF000000;
    }

    @ModifyConstant(method = "renderBorder", constant = @Constant(intValue = -6250336), require = 0)
    private int yin$scrollBorder(int original) {
        return Theme.BORDER | 0xFF000000;
    }

    @ModifyConstant(method = {"renderItem", "renderBorder"}, constant = @Constant(intValue = -16777216), require = 0)
    private int yin$inside(int original) {
        return Theme.SURFACE | 0xFF000000;
    }
}
