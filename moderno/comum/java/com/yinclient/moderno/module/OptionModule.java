package com.yinclient.moderno.module;

import com.yinclient.module.Category;
import com.yinclient.module.impl.performance.OptionOverride;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/** Módulo que troca opções do jogo só enquanto está ligado. */
abstract class OptionModule extends YinModule {

    private static final class Entry {
        private final OptionOverride<?> override;
        private final BooleanSupplier wanted;

        private Entry(OptionOverride<?> override, BooleanSupplier wanted) {
            this.override = override;
            this.wanted = wanted;
        }
    }

    private final List<Entry> entries = new ArrayList<>();

    OptionModule(String name, Category category) {
        super(name, category);
    }

    final void option(BooleanSupplier wanted, OptionOverride<?> override) {
        entries.add(new Entry(override, wanted));
    }

    @Override
    public void tick() {
        for (Entry entry : entries) {
            if (entry.wanted.getAsBoolean()) {
                entry.override.apply();
            } else {
                entry.override.release();
            }
        }
    }

    private void release() {
        for (Entry entry : entries) {
            entry.override.release();
        }
    }

    @Override
    protected void disable() {
        release();
    }

    @Override
    public void shutdown() {
        release();
    }

    @Override
    public void beforeOptionsSave() {
        for (Entry entry : entries) {
            entry.override.suspend();
        }
    }

    @Override
    public void afterOptionsSave() {
        for (Entry entry : entries) {
            entry.override.resume();
        }
    }
}
