package com.yinclient.module.impl.visual;

import com.yinclient.module.Category;
import com.yinclient.module.Module;
import com.yinclient.setting.ColorSetting;

/** Cor do brilho dos itens encantados (na mão, no chão e no inventário). */
public class GlintColorizer extends Module {

    private static GlintColorizer instance;

    private final ColorSetting color = register(new ColorSetting("Cor", 0xFF6C8CFF));

    public GlintColorizer() {
        super("Glint Colorizer", "Muda a cor do brilho dos itens encantados.", Category.VISUAL);
        instance = this;
    }

    public static int color(int original) {
        return instance == null || !instance.isEnabled() ? original : instance.color.current();
    }
}
