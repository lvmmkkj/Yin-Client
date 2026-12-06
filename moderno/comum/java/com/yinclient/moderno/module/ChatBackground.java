package com.yinclient.moderno.module;

import com.yinclient.module.Category;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.ColorSetting;

/** Muda só o fundo das linhas do chat do próprio jogo. */
final class ChatBackground extends YinModule {

    /** Opacidade, de 0 a 255, que o jogo usa no fundo de uma linha sem esmaecer. */
    private static final int VANILLA_ALPHA = 127;

    private final BooleanSetting visible = register(new BooleanSetting("Exibir fundo", true));
    private final ColorSetting color = register(new ColorSetting("Cor e transparência", 0x80101218));

    ChatBackground() {
        super("Chat Background", Category.VISUAL);
    }

    @Override
    public int chatBackground(int original) {
        return visible.get() ? blend(color.current(), original) : 0;
    }

    /** Mantém o esmaecimento que o jogo aplica às mensagens antigas. */
    static int blend(int chosen, int original) {
        float fade = Math.min(1.0F, (original >>> 24) / (float) VANILLA_ALPHA);
        return Math.round((chosen >>> 24) * fade) << 24 | chosen & 0x00FFFFFF;
    }
}
