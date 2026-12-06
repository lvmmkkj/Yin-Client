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

    public static float fovDivisor() {
        float divisor = 1.0F;
        if (core != null) {
            for (YinModule module : core.modules()) {
                if (module.isEnabled()) {
                    divisor *= module.fovDivisor();
                }
            }
        }
        return divisor;
    }

    public static boolean scroll(double amount) {
        if (core != null && amount != 0) {
            for (YinModule module : core.modules()) {
                if (module.isEnabled() && module.scroll(amount > 0 ? 1 : -1)) {
                    return true;
                }
            }
        }
        return false;
    }

    public static boolean turn(Object entity, double x, double y) {
        if (core != null && core.platform().isSelf(entity)) {
            for (YinModule module : core.modules()) {
                if (module.isEnabled() && module.turn(x, y)) {
                    return true;
                }
            }
        }
        return false;
    }

    public static float[] cameraAngles() {
        if (core != null) {
            for (YinModule module : core.modules()) {
                float[] angles = module.isEnabled() ? module.cameraAngles() : null;
                if (angles != null) {
                    return angles;
                }
            }
        }
        return null;
    }

    public static void attack(Object target) {
        if (core != null) {
            for (YinModule module : core.modules()) {
                if (module.isEnabled()) {
                    module.attack(target);
                }
            }
        }
    }

    public static boolean hidesCrosshair() {
        if (core != null) {
            for (YinModule module : core.modules()) {
                if (module.isEnabled() && module.hidesCrosshair()) {
                    return true;
                }
            }
        }
        return false;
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
