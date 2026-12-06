package com.yinclient.moderno.module;

import com.yinclient.moderno.core.Platform;
import com.yinclient.moderno.core.Scene.Target;
import com.yinclient.moderno.core.WorldPainter;
import com.yinclient.module.Category;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.ColorSetting;
import com.yinclient.setting.NumberSetting;

/** Caixas de colisão das entidades. O teste de profundidade fica ligado: nada aparece através de paredes. */
final class Hitboxes extends YinModule {

    private static final double LOOK_LENGTH = 2.0;

    private final ColorSetting color = register(new ColorSetting("Cor", 0xFFFFFFFF));
    private final NumberSetting thickness = new NumberSetting("Espessura", 1.5, 1.0, 5.0, 0.5);
    private final BooleanSetting playersOnly = register(new BooleanSetting("Só jogadores", false));
    private final BooleanSetting others = register(new BooleanSetting("Itens e projéteis", false));
    private final BooleanSetting lookLine = register(new BooleanSetting("Linha de visão", false));

    private final Platform platform;

    Hitboxes(Platform platform) {
        super("Hitboxes", Category.PVP);
        this.platform = platform;
        if (platform.lineWidth()) {
            register(thickness);
        }
    }

    @Override
    public void world(WorldPainter painter, boolean outlineWanted) {
        int tint = color.current();
        float width = thickness.getFloat();
        for (Target target : platform.targets()) {
            if (playersOnly.get() ? !target.player : !target.living && !others.get()) {
                continue;
            }
            painter.box(target.box, tint, width);
            if (lookLine.get() && target.living) {
                double[] eye = target.eye;
                painter.line(eye[0], eye[1], eye[2], eye[0] + target.look[0] * LOOK_LENGTH,
                        eye[1] + target.look[1] * LOOK_LENGTH, eye[2] + target.look[2] * LOOK_LENGTH, tint, width);
            }
        }
    }
}
