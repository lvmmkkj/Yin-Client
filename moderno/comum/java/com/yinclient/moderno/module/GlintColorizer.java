package com.yinclient.moderno.module;

import com.yinclient.module.Category;
import com.yinclient.setting.ColorSetting;

/** Muda a cor do brilho dos itens encantados. */
public final class GlintColorizer extends YinModule {

    private static GlintColorizer instance;

    private final ColorSetting color = register(new ColorSetting("Cor", 0xFFCC3333));
    private int applied;
    private int wait;

    GlintColorizer() {
        super("Glint Colorizer", Category.VISUAL);
        instance = this;
    }

    /** Um pixel do brilho com a cor escolhida; sem o módulo, o pixel do jogo. */
    public static int tint(int pixel, boolean redFirst) {
        GlintColorizer module = instance;
        if (module == null || !module.isEnabled()) {
            return pixel;
        }
        int rgb = module.color.current();
        int light = Math.max(pixel & 255, Math.max(pixel >> 8 & 255, pixel >> 16 & 255));
        int red = (rgb >> 16 & 255) * light / 255;
        int green = (rgb >> 8 & 255) * light / 255;
        int blue = (rgb & 255) * light / 255;
        return pixel & 0xFF000000 | (redFirst ? blue : red) << 16 | green << 8 | (redFirst ? red : blue);
    }

    @Override
    public void tick() {
        // A textura só é refeita quando a cor muda; no arco-íris, poucas vezes por segundo.
        if (wait > 0) {
            wait--;
        } else if (color.current() != applied) {
            applied = color.current();
            wait = 4;
            com.yinclient.moderno.core.GlintReload.run();
        }
    }

    @Override
    protected void disable() {
        applied = 0;
        wait = 0;
        com.yinclient.moderno.core.GlintReload.run();
    }
}
