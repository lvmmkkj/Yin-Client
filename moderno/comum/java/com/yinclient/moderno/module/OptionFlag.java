package com.yinclient.moderno.module;

import com.yinclient.module.Category;

/** Módulo sem opções cujo efeito é decidido por um dos ganchos do jogo. */
final class OptionFlag extends YinModule {

    enum Effect { OWN_NAME, MINIMAL_BOBBING, WATER_OVERLAY, OLD_SWING, ITEM_PHYSICS }

    private final Effect effect;

    OptionFlag(String name, Category category, Effect effect) {
        super(name, category);
        this.effect = effect;
    }

    @Override
    public boolean showsOwnName() {
        return effect == Effect.OWN_NAME;
    }

    @Override
    public boolean hidesCameraBobbing() {
        return effect == Effect.MINIMAL_BOBBING;
    }

    @Override
    public boolean hidesWaterOverlay() {
        return effect == Effect.WATER_OVERLAY;
    }
}
