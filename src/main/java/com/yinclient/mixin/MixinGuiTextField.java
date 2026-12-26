package com.yinclient.mixin;

import com.yinclient.render.Theme;
import net.minecraft.client.gui.GuiTextField;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** As caixas de texto do jogo nas cores do client. */
@Mixin(GuiTextField.class)
public class MixinGuiTextField {

    @ModifyConstant(method = "drawTextBox", constant = @Constant(intValue = -6250336))
    private int yinclient$border(int color) {
        return 0xFF3A4258;
    }

    @ModifyConstant(method = "drawTextBox", constant = @Constant(intValue = -16777216))
    private int yinclient$fill(int color) {
        return 0xFF151A25;
    }
}
