package com.yinclient.moderno.module;

import com.yinclient.module.Category;
import com.yinclient.setting.ModeSetting;
import com.yinclient.setting.NumberSetting;

/** Fixa o horário do céu apenas na tela do jogador; o mundo continua igual. */
final class TimeChanger extends YinModule {

    private static final long DAY = 24000;
    private static final String CUSTOM = "Personalizado";

    private final ModeSetting preset = register(new ModeSetting("Horário", "Meio-dia",
            "Amanhecer", "Meio-dia", "Pôr do sol", "Meia-noite", CUSTOM));
    private final NumberSetting custom = register(new NumberSetting("Hora personalizada", 6000, 0, 23500, 500));

    TimeChanger() {
        super("Time Changer", Category.VISUAL);
    }

    private long chosen() {
        switch (preset.get()) {
            case "Amanhecer":
                return 23000;
            case "Meio-dia":
                return 6000;
            case "Pôr do sol":
                return 12500;
            case "Meia-noite":
                return 18000;
            default:
                return custom.get().longValue();
        }
    }

    @Override
    public long skyTime(long time) {
        // O dia continua o mesmo, para a fase da lua não mudar.
        return time - Math.floorMod(time, DAY) + chosen();
    }
}
