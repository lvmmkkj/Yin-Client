package com.yinclient.module.impl.visual;

import com.yinclient.module.Category;
import com.yinclient.module.Module;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.ColorSetting;

/** Muda só o fundo das linhas do chat do próprio jogo. */
public class ChatBackground extends Module {

    /** Opacidade, de 0 a 255, que o jogo usa no fundo de uma linha sem esmaecer. */
    private static final int VANILLA_ALPHA = 127;

    private final BooleanSetting visible = register(new BooleanSetting("Exibir fundo", true));
    private final ColorSetting color = register(new ColorSetting("Cor e transparência", 0x80101218));

    public ChatBackground() {
        super("Chat Background", "Cor, transparência ou nenhum fundo no chat do jogo.", Category.VISUAL);
    }

    @Override
    protected int chatBackground(int original) {
        return visible.get() ? blend(color.current(), original) : 0;
    }

    /** Mantém o esmaecimento que o jogo aplica às mensagens antigas. */
    static int blend(int chosen, int original) {
        float fade = Math.min(1.0F, (original >>> 24) / (float) VANILLA_ALPHA);
        return Math.round((chosen >>> 24) * fade) << 24 | chosen & 0x00FFFFFF;
    }
}
