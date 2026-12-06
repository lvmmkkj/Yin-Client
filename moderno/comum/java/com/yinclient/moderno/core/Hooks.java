package com.yinclient.moderno.core;

import com.yinclient.moderno.module.YinModule;

/** Ponte entre os mixins e os módulos. Antes de o client iniciar, o jogo segue igual. */
public final class Hooks {

    private static YinCore core;
    private static boolean saving;

    private Hooks() {
    }

    static void attach(YinCore attached) {
        core = attached;
    }

    /** Verdadeiro enquanto o jogo grava as opções. */
    public static boolean saving() {
        return saving;
    }

    public static boolean draws(Object entity, double cameraX, double cameraY, double cameraZ) {
        if (core != null) {
            for (YinModule module : core.modules()) {
                if (module.isEnabled() && !module.rendersEntity(entity, cameraX, cameraY, cameraZ)) {
                    return false;
                }
            }
        }
        return true;
    }

    public static boolean allowsParticle() {
        if (core != null) {
            for (YinModule module : core.modules()) {
                if (module.isEnabled() && !module.allowsParticle()) {
                    return false;
                }
            }
        }
        return true;
    }

    public static void beforeOptionsSave() {
        if (core != null) {
            saving = true;
            for (YinModule module : core.modules()) {
                if (module.isEnabled()) {
                    module.beforeOptionsSave();
                }
            }
        }
    }

    public static void afterOptionsSave() {
        if (core != null) {
            for (YinModule module : core.modules()) {
                if (module.isEnabled()) {
                    module.afterOptionsSave();
                }
            }
            saving = false;
        }
    }
}
