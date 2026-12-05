package com.yinclient.module.impl.performance;

import com.yinclient.module.Category;
import com.yinclient.module.hud.TextHudModule;
import com.yinclient.setting.BooleanSetting;
import net.minecraft.client.Minecraft;

public class FpsDisplay extends TextHudModule {

    private final BooleanSetting colorByFps = register(new BooleanSetting("Cor pelo desempenho", false));

    public FpsDisplay() {
        super("FPS Display", "Mostra os quadros por segundo.", Category.PERFORMANCE, 99, 19, "FPS");
    }

    @Override
    protected String value() {
        return Integer.toString(Minecraft.getDebugFPS());
    }

    @Override
    protected String widestValue() {
        return "0000";
    }

    @Override
    protected String standard(String label, String value) {
        return value + " " + label;
    }

    @Override
    protected Integer labelColor() {
        if (!colorByFps.get()) {
            return null;
        }
        int fps = Minecraft.getDebugFPS();
        if (fps >= 60) {
            return 0xFF7CC4FF;
        }
        return fps >= 30 ? 0xFFF2C94C : 0xFFE5636B;
    }
}
