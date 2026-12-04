package com.yinclient.module.impl.performance;

import com.yinclient.module.Category;
import com.yinclient.module.Module;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.GameSettings;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.UnaryOperator;

/**
 * Módulo que altera opções do jogo só enquanto está ativo. O options.txt continua
 * guardando as escolhas do jogador, mesmo que o jogo feche de forma inesperada.
 */
abstract class OptionModule extends Module {

    private static final class Entry {
        private final OptionOverride<?> override;
        private final BooleanSupplier wanted;
        /** Opções que só aparecem depois de reconstruir os pedaços do mundo. */
        private final boolean reload;

        private Entry(OptionOverride<?> override, BooleanSupplier wanted, boolean reload) {
            this.override = override;
            this.wanted = wanted;
            this.reload = reload;
        }
    }

    private final List<Entry> entries = new ArrayList<Entry>();

    OptionModule(String name, String description) {
        super(name, description, Category.PERFORMANCE);
    }

    final <T> void option(BooleanSupplier wanted, boolean reload, final Function<GameSettings, T> reader,
                          final OptionWriter<T> writer, UnaryOperator<T> target) {
        OptionOverride<T> override = new OptionOverride<T>(
                () -> reader.apply(settings()),
                value -> writer.write(settings(), value),
                target);
        entries.add(new Entry(override, wanted, reload));
    }

    interface OptionWriter<T> {
        void write(GameSettings settings, T value);
    }

    private static GameSettings settings() {
        return Minecraft.getMinecraft().gameSettings;
    }

    private static boolean ready() {
        Minecraft mc = Minecraft.getMinecraft();
        return mc != null && mc.gameSettings != null;
    }

    @Override
    protected void onEnable() {
        refresh(true);
    }

    @Override
    protected void onTick() {
        refresh(true);
    }

    @Override
    protected void onDisable() {
        refresh(false);
    }

    @Override
    protected void onShutdown() {
        refresh(false);
    }

    private void refresh(boolean active) {
        if (!ready()) {
            return;
        }
        boolean reload = false;
        for (Entry entry : entries) {
            boolean changed = active && entry.wanted.getAsBoolean()
                    ? entry.override.apply()
                    : entry.override.release();
            reload |= changed && entry.reload;
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (reload && mc.renderGlobal != null) {
            mc.renderGlobal.loadRenderers();
        }
    }

    @Override
    protected void onBeforeOptionsSave() {
        if (ready()) {
            for (Entry entry : entries) {
                entry.override.suspend();
            }
        }
    }

    @Override
    protected void onAfterOptionsSave() {
        if (ready()) {
            for (Entry entry : entries) {
                entry.override.resume();
            }
        }
    }
}
