package com.yinclient.moderno.module;

import com.yinclient.module.Category;
import com.yinclient.setting.Setting;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Base dos módulos das versões novas. */
public abstract class YinModule {

    private final String name;
    private final Category category;
    private final List<Setting<?>> settings = new ArrayList<>();
    private Runnable changeListener;
    private boolean enabled;

    protected YinModule(String name, Category category) {
        this.name = name;
        this.category = category;
    }

    protected final <S extends Setting<?>> S register(S setting) {
        settings.add(setting);
        return setting;
    }

    public final String name() {
        return name;
    }

    public final Category category() {
        return category;
    }

    public final List<Setting<?>> settings() {
        return Collections.unmodifiableList(settings);
    }

    /** Verdadeiro para opções mostradas no menu; posições ficam só no editor. */
    public boolean listed(Setting<?> setting) {
        return true;
    }

    public final boolean isEnabled() {
        return enabled;
    }

    public final void setEnabled(boolean value) {
        if (enabled == value) {
            return;
        }
        enabled = value;
        if (!value) {
            disable();
        }
        if (changeListener != null) {
            changeListener.run();
        }
    }

    public final void onChange(Runnable listener) {
        changeListener = listener;
    }

    public final void resetSettings() {
        for (Setting<?> setting : settings) {
            setting.reset();
        }
    }

    protected void disable() {
    }

    /** Falso para não desenhar a entidade, vista de uma câmera no ponto dado. */
    public boolean rendersEntity(Object entity, double cameraX, double cameraY, double cameraZ) {
        return true;
    }

    /** Falso para descartar uma partícula antes de ela entrar na tela. */
    public boolean allowsParticle() {
        return true;
    }

    /** O jogo vai gravar as opções: devolver as escolhas do jogador. */
    public void beforeOptionsSave() {
    }

    public void afterOptionsSave() {
    }

    /** O jogo está fechando. */
    public void shutdown() {
    }

    public void tick() {
    }

    /** Chamado a cada quadro, antes do desenho. */
    public void frame() {
    }
}
