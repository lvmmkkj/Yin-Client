package com.yinclient.module.impl.visual;

import com.yinclient.module.Category;
import com.yinclient.module.Module;
import com.yinclient.setting.ModeSetting;
import com.yinclient.setting.NumberSetting;

/** Fixa o horário do céu apenas na tela do jogador; o mundo continua igual. */
public class TimeChanger extends Module {

    private static final String CUSTOM = "Personalizado";

    private final ModeSetting preset = register(new ModeSetting("Horário", "Meio-dia",
            "Amanhecer", "Meio-dia", "Pôr do sol", "Meia-noite", CUSTOM));
    private final NumberSetting custom = register(new NumberSetting("Hora personalizada", 6000, 0, 23500, 500));

    public TimeChanger() {
        super("Time Changer", "Fixa o horário do dia na sua tela.", Category.VISUAL);
    }

    @Override
    protected long modifySkyTime(long time) {
        String mode = preset.get();
        if ("Amanhecer".equals(mode)) {
            return 23000;
        }
        if ("Meio-dia".equals(mode)) {
            return 6000;
        }
        if ("Pôr do sol".equals(mode)) {
            return 12500;
        }
        if ("Meia-noite".equals(mode)) {
            return 18000;
        }
        return custom.get().longValue();
    }
}
