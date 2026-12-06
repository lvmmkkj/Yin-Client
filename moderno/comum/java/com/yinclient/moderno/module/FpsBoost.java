package com.yinclient.moderno.module;

import com.yinclient.moderno.core.Performance.EntityKind;
import com.yinclient.moderno.core.Performance.Tweak;
import com.yinclient.moderno.core.Platform;
import com.yinclient.module.Category;
import com.yinclient.module.impl.performance.OptionOverride;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.NumberSetting;

/** Reúne ajustes gráficos leves, desfeitos ao desligar o módulo. */
final class FpsBoost extends OptionModule {

    /** Valor de "FPS máximo: ilimitado" nas opções do jogo. */
    private static final int UNLIMITED_FPS = 260;
    /** Limite usado enquanto o jogador está em outra janela. */
    private static final int BACKGROUND_FPS = 30;

    private final Platform platform;
    private final BooleanSetting noClouds = register(new BooleanSetting("Sem nuvens", true));
    private final BooleanSetting noShadows = register(new BooleanSetting("Sem sombras", true));
    private final BooleanSetting fastGraphics = register(new BooleanSetting("Gráficos rápidos", true));
    private final BooleanSetting noSmoothLight = register(new BooleanSetting("Sem luz suave", false));
    private final BooleanSetting fewParticles = register(new BooleanSetting("Poucas partículas", false));
    private final BooleanSetting noBlend = register(new BooleanSetting("Sem mistura de biomas", true));
    private final BooleanSetting unlimited = register(new BooleanSetting("Sem limite de FPS", true));
    private final BooleanSetting calmBackground = register(new BooleanSetting("Poupar em 2º plano", true));
    private final BooleanSetting cullDrops = register(new BooleanSetting("Ocultar itens longe", true));
    private final NumberSetting dropRange = register(new NumberSetting("Alcance dos itens", 32, 16, 64, 4));
    private final BooleanSetting cullDecor = register(new BooleanSetting("Ocultar quadros longe", true));
    private final NumberSetting decorRange = register(new NumberSetting("Alcance dos quadros", 48, 24, 64, 4));

    FpsBoost(Platform platform) {
        super("FPS Boost", Category.PERFORMANCE);
        this.platform = platform;
        tweak(noClouds, Tweak.CLOUDS);
        tweak(noShadows, Tweak.ENTITY_SHADOWS);
        tweak(fastGraphics, Tweak.FAST_GRAPHICS);
        tweak(noSmoothLight, Tweak.SMOOTH_LIGHT);
        tweak(fewParticles, Tweak.PARTICLES);
        tweak(noBlend, Tweak.BIOME_BLEND);
        tweak(unlimited, Tweak.VSYNC);
        // Os dois ajustes mexem no mesmo limite, por isso são uma troca só.
        option(() -> unlimited.get() || background(), platform.frameLimit(
                chosen -> background() ? Math.min(chosen, BACKGROUND_FPS) : UNLIMITED_FPS));
    }

    private boolean background() {
        return calmBackground.get() && !platform.windowActive();
    }

    private void tweak(BooleanSetting setting, Tweak tweak) {
        for (OptionOverride<?> override : platform.tweak(tweak)) {
            option(setting::get, override);
        }
    }

    @Override
    public boolean rendersEntity(Object entity, double cameraX, double cameraY, double cameraZ) {
        if (!cullDrops.get() && !cullDecor.get()) {
            return true;
        }
        EntityKind kind = platform.kind(entity);
        double range;
        if (kind == EntityKind.DROP && cullDrops.get()) {
            range = dropRange.get();
        } else if (kind == EntityKind.DECOR && cullDecor.get()) {
            range = decorRange.get();
        } else {
            return true;
        }
        double[] box = platform.bounds(entity);
        double x = (box[0] + box[3]) / 2 - cameraX;
        double y = (box[1] + box[4]) / 2 - cameraY;
        double z = (box[2] + box[5]) / 2 - cameraZ;
        return x * x + y * y + z * z <= range * range;
    }
}
