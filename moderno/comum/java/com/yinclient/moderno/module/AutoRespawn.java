package com.yinclient.moderno.module;

import com.yinclient.moderno.core.Platform;
import com.yinclient.module.Category;

/** Sai da tela de morte sozinho; no hardcore a tela fica. */
final class AutoRespawn extends YinModule {

    private final Platform platform;
    private int waited;

    AutoRespawn(Platform platform) {
        super("Auto Respawn", Category.PVP);
        this.platform = platform;
    }

    @Override
    public void tick() {
        if (!platform.canRespawn()) {
            waited = 0;
        } else if (++waited == 20) {
            platform.respawn();
        }
    }
}
