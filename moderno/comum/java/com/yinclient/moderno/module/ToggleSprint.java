package com.yinclient.moderno.module;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.moderno.core.Gameplay.Hotkey;
import com.yinclient.moderno.core.Platform;
import com.yinclient.moderno.core.Scene;
import com.yinclient.module.Category;
import com.yinclient.module.hud.TextFormat;
import com.yinclient.module.impl.performance.OptionOverride;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.ModeSetting;
import com.yinclient.setting.StringSetting;

import java.util.ArrayList;
import java.util.List;

/** Corre e agacha sem segurar as teclas, como o ToggleSneak / Sprint do 1.8.9. */
final class ToggleSprint extends Hud {

    private static final String BRACKETS = "[Texto]";
    private static final String PLAIN = "Só texto";
    private static final String NO_KEY = "Nenhuma";
    private static final int PADDING = 4;
    private static final int LINE = 10;

    private final Platform platform;
    private final BooleanSetting sprint = register(new BooleanSetting("Correr automaticamente", true));
    private final BooleanSetting sneak = register(new BooleanSetting("Agachar com um toque", false));
    private final BooleanSetting showText = register(new BooleanSetting("Mostrar texto na tela", true));
    private final ModeSetting format = register(new ModeSetting("Formato", BRACKETS, BRACKETS, PLAIN));
    private final StringSetting sprintText = register(
            new StringSetting("Texto correndo", "Correndo (alternado)", 40));
    private final StringSetting sneakText = register(
            new StringSetting("Texto agachado", "Agachado (alternado)", 40));
    private final ModeSetting key = register(new ModeSetting("Tecla para pausar", Hotkey.V.label(), keys()));
    private final StringSetting flyText = register(new StringSetting("Texto voando", "Voando", 40));

    /** Usa o "Agachar: alternar" do próprio jogo, sem gravar a troca nas opções. */
    private final OptionOverride<Boolean> toggleSneak;
    private boolean sprintHeld;
    /** A tecla pausa e retoma o correr e o agachar sem desligar o módulo, como o V do 1.8.9. */
    private boolean paused;
    private boolean keyWasDown;

    ToggleSprint(Platform platform) {
        super("ToggleSneak / Sprint", Category.PVP, 22, 1);
        this.platform = platform;
        this.toggleSneak = platform.toggleSneak(current -> true);
    }

    private static String[] keys() {
        String[] labels = Hotkey.labels();
        String[] all = new String[labels.length + 1];
        all[0] = NO_KEY;
        System.arraycopy(labels, 0, all, 1, labels.length);
        return all;
    }

    private boolean sprinting() {
        return sprint.get() && !paused;
    }

    private boolean sneaking() {
        return sneak.get() && !paused;
    }

    @Override
    public void tick() {
        boolean down = !NO_KEY.equals(key.get()) && platform.inWorld() && !platform.screenOpen()
                && platform.hotkeyDown(Hotkey.of(key.get()));
        if (down && !keyWasDown) {
            paused = !paused;
        }
        keyWasDown = down;
        if (sneaking()) {
            toggleSneak.apply();
        } else {
            toggleSneak.release();
        }
        if (sprinting() && platform.inWorld() && !platform.screenOpen()) {
            platform.holdSprint(true);
            sprintHeld = true;
        } else if (!sprinting()) {
            releaseSprint();
        }
    }

    @Override
    protected void disable() {
        toggleSneak.release();
        releaseSprint();
    }

    @Override
    public void shutdown() {
        toggleSneak.release();
    }

    @Override
    public void beforeOptionsSave() {
        toggleSneak.suspend();
    }

    @Override
    public void afterOptionsSave() {
        toggleSneak.resume();
    }

    private void releaseSprint() {
        if (sprintHeld) {
            sprintHeld = false;
            platform.holdSprint(false);
        }
    }

    private List<String> lines() {
        List<String> lines = new ArrayList<>();
        if (editing()) {
            add(lines, sprintText);
            add(lines, sneakText);
            return lines;
        }
        Scene.Motion motion = showText.get() && platform.inWorld() ? platform.motion() : null;
        if (motion == null) {
            return lines;
        }
        if (motion.flying) {
            add(lines, flyText);
        } else if (sneaking() && motion.sneaking) {
            add(lines, sneakText);
        } else if (sprinting()) {
            add(lines, sprintText);
        }
        return lines;
    }

    private void add(List<String> lines, StringSetting text) {
        if (!text.get().isEmpty()) {
            String value = TextFormat.colorize(text.get());
            lines.add(BRACKETS.equals(format.get()) ? "[" + value + "]" : value);
        }
    }

    @Override
    protected int contentWidth(Canvas canvas) {
        int widest = 0;
        for (String line : lines()) {
            widest = Math.max(widest, canvas.textWidth(line));
        }
        return widest == 0 ? 0 : widest + 2 * PADDING;
    }

    @Override
    protected int contentHeight(Canvas canvas) {
        int count = lines().size();
        return count == 0 ? 0 : count * LINE + 2 * PADDING - 1;
    }

    @Override
    protected void drawContent(Canvas canvas) {
        List<String> lines = lines();
        if (lines.isEmpty()) {
            return;
        }
        box(canvas, 0, 0, contentWidth(canvas), contentHeight(canvas));
        for (int i = 0; i < lines.size(); i++) {
            text(canvas, lines.get(i), PADDING, PADDING + i * LINE);
        }
    }
}
