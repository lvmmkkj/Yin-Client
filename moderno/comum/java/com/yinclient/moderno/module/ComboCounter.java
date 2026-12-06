package com.yinclient.moderno.module;

import com.yinclient.moderno.core.Platform;
import com.yinclient.module.Category;
import com.yinclient.module.impl.pvp.ComboTracker;
import com.yinclient.setting.NumberSetting;

import java.util.function.Supplier;

/** Conta golpes seguidos sem levar dano. */
final class ComboCounter extends TextHud {

    private static final int TICKS_PER_SECOND = 20;

    private final NumberSetting timeout = register(new NumberSetting("Zerar após (s)", 3, 1, 10, 1));
    private final Platform platform;
    private final ComboTracker tracker;
    private Object player;

    static ComboCounter create(Platform platform) {
        ComboTracker tracker = new ComboTracker();
        Supplier<String> value = () -> Integer.toString(tracker.getCombo());
        return new ComboCounter(platform, tracker, value);
    }

    private ComboCounter(Platform platform, ComboTracker tracker, Supplier<String> value) {
        super("Combo Counter", Category.PVP, 50, 62, "Combo", "Combo: 000", value, () -> "Combo: " + value.get());
        this.platform = platform;
        this.tracker = tracker;
    }

    @Override
    public void attack(Object target) {
        int id = platform.livingId(target);
        if (id >= 0) {
            tracker.attack(id, platform.hurtTime(id));
        }
    }

    @Override
    public void tick() {
        if (player != platform.player()) {
            player = platform.player();
            tracker.reset();
        }
        if (player == null) {
            return;
        }
        int pending = tracker.getPendingTarget();
        tracker.tick(platform.ownHurtTime(), pending < 0 ? -1 : platform.hurtTime(pending),
                timeout.get().intValue() * TICKS_PER_SECOND);
    }

    @Override
    protected void disable() {
        tracker.reset();
    }
}
