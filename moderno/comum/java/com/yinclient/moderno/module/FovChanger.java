package com.yinclient.moderno.module;

import com.yinclient.moderno.core.Platform;
import com.yinclient.moderno.core.Scene.Motion;
import com.yinclient.module.Category;
import com.yinclient.module.impl.visual.FovMath;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.NumberSetting;

/** Campo de visão próprio e controle de quando o jogo pode alterá-lo. */
final class FovChanger extends OptionModule {

    private final BooleanSetting custom = register(new BooleanSetting("Campo de visão próprio", true));
    private final NumberSetting value = register(new NumberSetting("Campo de visão", 90, 30, 150, 1));
    private final BooleanSetting sprint = register(new BooleanSetting("Mudar ao correr", false));
    private final BooleanSetting potions = register(new BooleanSetting("Mudar com poções", false));
    private final BooleanSetting flight = register(new BooleanSetting("Mudar ao voar", false));
    private final BooleanSetting bow = register(new BooleanSetting("Mudar ao puxar o arco", true));

    private final Platform platform;

    FovChanger(Platform platform) {
        super("FOV Changer", Category.VISUAL);
        this.platform = platform;
        option(custom::get, platform.fieldOfView(chosen -> value.get().intValue()));
    }

    @Override
    public float fovModifier(float original) {
        Motion motion = platform.motion();
        // A luneta continua aproximando como no jogo.
        if (motion == null || motion.scoping) {
            return original;
        }
        float effects = FovMath.effects(motion.flying, motion.speed, motion.walkSpeed, motion.sprinting,
                motion.bowTicks, flight.get(), sprint.get(), potions.get(), bow.get());
        return 1.0F + (effects - 1.0F) * motion.effectScale;
    }
}
