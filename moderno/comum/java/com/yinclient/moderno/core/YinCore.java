package com.yinclient.moderno.core;

import com.yinclient.moderno.module.Hud;
import com.yinclient.moderno.module.Modules;
import com.yinclient.moderno.module.YinModule;
import com.yinclient.moderno.ui.MenuView;
import com.yinclient.setting.Setting;

import java.util.Collections;
import java.util.List;

/** Ponto central: módulos, perfil, tecla do menu e desenho do HUD. */
public final class YinCore {

    /** Espera, em ticks, depois da última mudança antes de gravar. */
    private static final int SAVE_DELAY = 20;

    private final Platform platform;
    private final Config config;
    private final List<YinModule> modules;
    private boolean menuKeyWasDown;
    private int saveIn = -1;

    public YinCore(Platform platform) {
        this.platform = platform;
        config = new Config(platform.configDirectory().resolve("yinclient"));
        modules = Collections.unmodifiableList(Modules.create(platform));
        config.load(modules);
        Hooks.attach(this);
        for (YinModule module : modules) {
            module.onChange(this::changed);
            for (Setting<?> setting : module.settings()) {
                watch(setting);
            }
        }
    }

    private <T> void watch(Setting<T> setting) {
        setting.addListener(value -> changed());
    }

    private void changed() {
        saveIn = SAVE_DELAY;
    }

    public Platform platform() {
        return platform;
    }

    public List<YinModule> modules() {
        return modules;
    }

    public void tick() {
        boolean down = platform.menuKeyDown();
        if (down && !menuKeyWasDown && platform.inWorld() && !platform.screenOpen()) {
            platform.open(new MenuView(this));
        }
        menuKeyWasDown = down;
        for (YinModule module : modules) {
            if (module.isEnabled()) {
                module.tick();
            }
        }
        if (saveIn > 0 && --saveIn == 0) {
            save();
        }
    }

    /** Grava agora, se houver mudança pendente. */
    public void flush() {
        if (saveIn >= 0) {
            save();
        }
    }

    /** Grava o perfil e desfaz o que os módulos mudaram no jogo. */
    public void shutdown() {
        flush();
        for (YinModule module : modules) {
            if (module.isEnabled()) {
                module.shutdown();
            }
        }
    }

    private void save() {
        saveIn = config.save(modules) ? -1 : SAVE_DELAY * 10;
    }

    /** Chamado a cada quadro do HUD. */
    public void renderHud(Canvas canvas, int width, int height) {
        boolean visible = platform.inWorld() && !platform.hudHidden();
        for (YinModule module : modules) {
            if (module.isEnabled()) {
                module.frame();
                if (visible) {
                    module.overlay(canvas, width, height);
                }
                if (visible && module instanceof Hud) {
                    ((Hud) module).draw(canvas, width, height);
                }
            }
        }
    }
}
